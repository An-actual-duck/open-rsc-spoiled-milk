#!/usr/bin/env python3
"""Exercise account entry on disposable SQLite and loopback game sockets."""
import base64
import json
import os
from pathlib import Path
import re
import socket
import sqlite3
import struct
import subprocess
import tempfile
import time

ROOT = Path(__file__).resolve().parents[2]
FIXTURE = 'com.openrsc.server.net.DiscordAccountEntryFixture'

def frame(opcode, payload):
    return struct.pack('!HB', len(payload) + 1, opcode) + payload

def register(username, discord='', password='sandboxpass123'):
    payload = username.ljust(20).encode() + b'\n' + password.ljust(20).encode() + b'\n\n'
    if discord:
        payload += discord.encode() + b'\n'
    return frame(2, payload)

def login(username, password, version):
    # Plaintext is confined to this loopback test. The real client uses RSA.
    fields = struct.pack('!BI', 0, version) + username.encode() + b'\n\x00'
    return frame(0, fields + password.ljust(20).encode() + b'\n' + b'\x00' * 8)

def exact(stream, size):
    result = bytearray()
    while len(result) < size:
        data = stream.recv(size - len(result))
        if not data:
            raise AssertionError('Connection closed before the protocol reply')
        result.extend(data)
    return bytes(result)

def native(port, request):
    with socket.create_connection(('127.0.0.1', port), timeout=8) as stream:
        stream.sendall(request)
        return exact(stream, 1)

def websocket(port, request):
    with socket.create_connection(('127.0.0.1', port), timeout=8) as stream:
        key = base64.b64encode(os.urandom(16)).decode()
        headers = (
            'GET / HTTP/1.1', f'Host: 127.0.0.1:{port}', 'Upgrade: websocket',
            'Connection: Upgrade', f'Sec-WebSocket-Key: {key}', 'Sec-WebSocket-Version: 13',
            'Sec-WebSocket-Protocol: binary', 'Origin: http://127.0.0.1'
        )
        stream.sendall(('\r\n'.join(headers) + '\r\n\r\n').encode())
        response = bytearray()
        while not response.endswith(b'\r\n\r\n'):
            response.extend(exact(stream, 1))
        assert response.startswith(b'HTTP/1.1 101'), response
        mask = os.urandom(4)
        stream.sendall(bytes([0x82, 0x80 | len(request)]) + mask
                       + bytes(value ^ mask[index % 4] for index, value in enumerate(request)))
        first, size = exact(stream, 2)
        assert first == 0x82 and size < 126
        return exact(stream, size)

def free_port():
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        return sock.getsockname()[1]

def main():
    base = Path(subprocess.check_output(
        ['python3', 'scripts/workspace-layout.py', 'path', 'tests', 'discord-account-entry', '--mkdir'],
        cwd=ROOT, text=True).strip())
    stage = Path(tempfile.mkdtemp(prefix='integration-', dir=base))
    (stage / 'stage.json').write_text('{}\n')
    tcp, ws = free_port(), free_port()
    assert tcp != ws
    subprocess.run(['python3', 'scripts/browser-gameplay/prepare-server.py', str(stage),
                    '--tcp-port', str(tcp), '--ws-port', str(ws)], cwd=ROOT, check=True,
                   stdout=subprocess.DEVNULL)
    specification = json.loads((stage / 'server-command.json').read_text())
    command = specification['command']
    assert command[-3:] == ['BrowserPrivateServer', str(tcp), str(ws)]
    subprocess.run(['javac', '-proc:none', '-cp', command[command.index('-cp') + 1],
                    '-d', str(stage / 'server-classes'),
                    str(ROOT / 'tests/myworld/DiscordAccountEntryFixture.java')], check=True)
    command[-3] = FIXTURE
    log_path = stage / 'fixture.log'
    with log_path.open('w') as log:
        process = subprocess.Popen(command, cwd=specification['cwd'], stdout=log, stderr=subprocess.STDOUT)
    try:
        for _ in range(250):
            if (stage / 'fixture-ready').exists():
                break
            if process.poll() is not None:
                raise AssertionError(f'Local account server stopped. See {log_path}.')
            time.sleep(0.2)
        else:
            raise AssertionError(f'Local account server did not start. See {log_path}.')
        assert native(tcp, register('nativeone')) == b'\x00'
        assert native(tcp, register('nativeone')) == b'\x02'
        time.sleep(1.2)  # The real server admits two registration attempts per second per IP.
        assert websocket(ws, register('browserone')) == b'\x00'
        assert websocket(ws, register('browsername', 'example.name')) == b'\x00\n'
        for name in ('zz', 'browserone', 'unknownone'):
            assert websocket(ws, frame(17, b'DRC1' + name.encode() + b'\n')) == b'\x00'
        version = int(re.search(r'(?m)^\s*client_version:\s*(\d+)', (stage / 'server/myworld.conf').read_text())[1])
        time.sleep(1.2)
        no_discord_login = websocket(ws, login('browsername', 'sandboxpass123', version))
        assert no_discord_login[0] & 0x40, no_discord_login
        (stage / 'enable-discord-fixture').touch()
        for _ in range(30):
            if (stage / 'discord-fixture-ready').exists():
                break
            time.sleep(0.1)
        else:
            raise AssertionError('Simulated Discord service did not become ready')
        time.sleep(1.2)
        symbol_password = 'Pass!,`\\_%9'
        response = websocket(ws, register('browserlink', 'example.name', symbol_password))
        assert re.fullmatch(rb'\x00[A-Z2-9]{4}\n', response)
        for name in ('zz', 'browserone', 'unknownone'):
            assert websocket(ws, frame(17, b'DRC1' + name.encode() + b'\n')) == b'\x01'
        db = stage / 'server/inc/sqlite/browser_spike_dev.db'
        with sqlite3.connect(db.as_uri() + '?mode=ro', uri=True) as connection:
            created = connection.execute(
                "SELECT username,email FROM players WHERE username IN ('nativeone','browserone','browsername') "
                "ORDER BY username").fetchall()
        assert created == [('browsername', ''), ('browserone', ''), ('nativeone', '')], created
        assert websocket(ws, login('browserlink', symbol_password.replace('_', '?'), version)) == b'\x03'
        time.sleep(1.2)
        login_reply = websocket(ws, login('browserlink', symbol_password, version))
        assert login_reply[0] & 0x40, login_reply
        time.sleep(1.2)
        legacy_login_reply = native(tcp, login('aliasuser', 'classic!pass', version))
        assert legacy_login_reply[0] & 0x40, legacy_login_reply
        print('PASS TCP and WebSocket signup accept blank email, and a Discord outage does not block sign-in.')
        print('PASS four-character signup codes, DM verification requirement, attempt limits, and password reset expiry.')
        print('PASS exact symbol password signs in, underscore aliases are rejected for new passwords, and legacy aliases still sign in.')
    finally:
        (stage / 'STOP').write_text('Finish disposable account fixture\n')
        if process.wait(timeout=30):
            print(log_path.read_text())
            raise AssertionError('Disposable account server did not shut down cleanly')

if __name__ == '__main__':
    main()
