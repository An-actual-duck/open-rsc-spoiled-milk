The standard release connects to a public server that anyone is welcome to join. If you'd prefer a private server this is how to go about it

## Which File Do I Use?

.bat for windows, .sh for linux


## First Time Setup

1. Install a Java Development Kit (JDK) if you do not already have one.
   - Windows: install the `Adoptium Temurin JDK 17`. The launchers look for a
     JDK in `JAVA_HOME`, standard installation folders and on `PATH`.
   - Linux: install Java from your distro app store or package manager. Java 17
     is a good choice.
2. Download this repo.
   - If you do not use Git, use GitHub's green `Code` button, choose
     `Download ZIP`, then extract the ZIP somewhere easy to find.
   - Do not run the files from inside the ZIP. Extract it first.
3. Open the `scripts/private-server` folder.
4. Run the server file for your system.
5. Wait for the server window to finish building and say it is running.
6. To play with the released interface, extract the [private client ZIP](https://github.com/An-actual-duck/spoiled-milk-private-server/releases/latest/download/spoiled-milk-private-client.zip). Open its `client` folder and start **Play Spoiled Milk.cmd** (Windows), **Play Spoiled Milk.command** (macOS), or `sh ./play-spoiled-milk.sh` (Linux). Its defaults connect to the Core server on this PC at `127.0.0.1:43615`. Developers can also use the repo client launcher.
7. Register or log in from the client.

The private desktop clients enable the same HD interface as the player
download. On Windows, `client.bat` repairs missing or damaged cached OpenGL
libraries. If a download fails, the launcher can build and start the software
client. On Linux, run `scripts/download-lwjgl.sh` to install the libraries
before starting the client.

On Windows, closing the private server window requests a graceful shutdown
and lets the server save players before it stops. Keep the window open until
everyone is ready to leave. If the server hangs during shutdown, the launcher
forces its processes to stop after 90 seconds.

The first server launch creates a local save database for you. After that, the
same database is reused so characters and progress remain.

## What The Server File Does

The server launcher does these steps for you:

- Checks that Java is available.
- Creates `server/inc/sqlite/myworld_dev.db` if it does not exist yet.
- Points the repo client to `localhost` and the `server_port` in
  `server/myworld.conf`. The default is `43615`.
- Builds the server.
- Starts the server.

You normally do not need to run anything else.

## If The Linux File Does Not Open

Some Linux desktops do not run `.sh` files when you double click them. The easy way to handle it is to right click the file,
choose properties, click permissions, check off "Allow executing file as a program." From now on double click works just fine

The slightly more cumbersome way is to open the Terminal app, drag the `.sh` into the terminal window, and press
Enter. If dragging does not work, type this from the repo folder:

```text
sh "scripts/private-server/server.sh"
```

For the client:

```text
sh "scripts/private-server/client.sh"
```

## Playing With Friends On The Same Network

If your friends are on the same home network:

1. Start your server with `server.bat` or `server.sh`.
2. Find your computer's local IP address.
   - Windows: open Command Prompt, type `ipconfig`, and look for `IPv4 Address`.
   - Linux: open Network settings and check connection details, or open Terminal
     and type `hostname -I`.
3. Give your friends that address and the `server_port` from `server/myworld.conf` (default `43615`).
4. On each friend's computer, follow **Changing the client address** below.

## Playing Over The Internet

Hosting over the internet usually requires port forwarding.

1. Find your public IP address by searching the web for `what is my IP`.
2. Log in to your router.
3. Forward the configured TCP port to the computer running the server.
4. Allow incoming connections on that port through the host firewall.
5. Give your friends your public address and forwarded port. They enter those in the private client as described below.

Every router is different. The easiest search is usually:

```text
your router model port forward
```

If your public IP address changes later, your friends will need the new address.

## Changing the client address

Download and extract the [private client ZIP](https://github.com/An-actual-duck/spoiled-milk-private-server/releases/latest/download/spoiled-milk-private-client.zip). Open the top-level `Config.txt` alongside the `client` folder. Set `ip` and `port` to the values your host gave you. For example, a friend on the same network might use:

```ini
ip=192.168.1.50
port=43617
```

Save the file, then open the `client` folder and use the Play launcher from step 6. It reads your settings on each launch. For solo play on the host PC, the defaults are `127.0.0.1` and `43615`.

The source launchers in `scripts/private-server` are for development on the host PC. They set the source client's cache address to `localhost` each time they run.

## Save Data And Resets

Your local private-server save data is here:

```text
server/inc/sqlite/myworld_dev.db
```

Back up that file if you care about the characters on your private server.

To intentionally start over, close the server, delete `myworld_dev.db`, and run
the server launcher again. It will create a fresh database from the included
seed.

## Common Problems

- The server window closes right away: Java may not be installed, or the files
  may not have been extracted correctly.
- Windows says the private server is already starting or its port is in
  use: check the first server window. Once the world is online, run the client.
- If the client is waiting for the server, start the server and keep its window open. The client retries automatically while the connection is refused.
- Friends cannot connect: check that they are using your IP address, not
  `localhost`.
- Internet friends cannot connect: port forwarding or firewall settings are the
  usual cause.
- If another app uses the port, change `server_port` in `server/myworld.conf`
  and restart the server and local client launchers. Both read the configured
  port.
