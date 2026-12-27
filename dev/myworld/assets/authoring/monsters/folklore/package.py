"""Export the approved NPCs without modifying a game archive or any master."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import struct
import subprocess
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[5]
PLAN = ROOT / 'docs/myworld/proposed-work-plans/japanese-inspired-region.md'
KAPPA = '258ff3320d54f3eb3aa5a1ea2505ebc58975b06f'
VIEWS = ['front', 'front-right', 'right', 'rear-right', 'back', 'rear-left', 'left', 'front-left']
CYCLE = [0, 1, 2, 1]
# Outfit, design section, NPC equipment layers in slots 5–9, weapon, attack sample.
OUTFITS = {
    'ninja': ('Ninja', 'Mountain village', 'hood tunic trousers wraps boots', 'heldshuriken', 4),
    'samurai': ('Samurai', 'Samurai city', 'kabuto cuirass tassets bracers greaves', 'two-handed sword', 4),
    'temple-caster': ('Sokutai caster', 'Rival temple clan', 'cap robe hakama sleeves shoes', None, 0),
}
# Artwork names are explicit so older experiments never get picked up by globbing.
MONSTERS = {
    'kappa': ('Kappa', 'Kappa family', ['claw', 'sumo-strike']),
    'spiked-kappa': ('Spiked Kappa', 'Kappa family', ['claw', 'shell-slam']),
    'river-kappa': ('River Kappa', 'Kappa family', ['claw', 'water-cast']),
    'oni-red': ('Red Oni', 'Red and Blue Oni', ['club-swing', 'ground-slam']),
    'oni-blue': ('Blue Oni', 'Red and Blue Oni', ['club-swing', 'ground-slam']),
    'karasu-tengu': ('Karasu Tengu', 'Karasu Tengu', ['draw-cut', 'cross-slash']),
    'daitengu': ('Daitengu', 'Daitengu', ['kunai', 'mountain-gale']),
    'kirin': ('Kirin', 'Kirin support summon', []),
    'kyubi-no-kitsune': ('Nine-tailed Kitsune', 'Nine-tailed Kitsune', ['foxfire', 'illusion']),
    'raiju': ('Raijū', 'Raijū', ['bite', 'thunder-claw']),
    'tanuki': ('Tanuki', 'Tanuki', []),
}
NOTES = {
    'ninja': 'Shuriken in slot 4. Use the NPC hood and tunic for single-tint rendering.',
    'samurai': 'Steel two-handed sword in slot 4. The armor remains independently wearable.',
    'temple-caster': 'Standard combat fitting only. Dedicated casting poses await spell selection.',
    'kappa': 'Smooth shell. Single-target palm contact on the second pose.',
    'spiked-kappa': 'Shell slam hits around the Kappa with a chance to inflict bleed.',
    'river-kappa': 'The water hand leaves the glyph on pose three. Traveling grab pending.',
    'oni-red': 'Ground slam around the target. Each affected player rolls for stagger.',
    'oni-blue': 'Charged ground slam. Each affected player rolls for stun.',
    'karasu-tengu': 'Grip, then three strikes. The second cut completes the X.',
    'daitengu': 'Fan stays in hand. Flying kunai and traveling gust are separate effects.',
    'kirin': 'Support summon for gathering and recovery. No offensive attack planned.',
    'kyubi-no-kitsune': 'Foxfire is the primary attack. Copies use weaker, single-target Foxfire and cannot summon.',
    'tanuki': 'Non-hostile NPC. Idle and walk complete in all directions. No attacks.',
    'raiju': 'Bite hits on the snap. Thunder Claw hits on the downward rake and can chain up to four times when another player is in range.',
}


def git(*args):
    return subprocess.check_output(['git', *args], cwd=ROOT)


def png_size(path):
    with path.open('rb') as f:
        header = f.read(24)
    if header[:8] != b'\x89PNG\r\n\x1a\n':
        raise ValueError(path)
    return list(struct.unpack('>II', header[16:24]))


def outfit(build, dest, record):
    key = dest.name
    _, _, parts, weapon, variant = OUTFITS[key]
    fit = build / 'fits' / key
    shutil.copytree(build / 'source' / key, dest / 'masters')
    shutil.copyfile(fit / 'index.html', dest / 'fitting.html')
    record.update(revision=(dest/'masters/revision.txt').read_text().strip(),
                  fitting='fitting.html', weaponSlot4=weapon, equipment={}, views={},
                  layerFirstFrames=[0, 3, 6, 9, 12, 9, 6, 3], layerCombat=[15, 16, 17],
                  mirroredLayerViews=VIEWS[5:])
    for slot, part in enumerate(parts.split(), 5):
        layers = [part]
        if key == 'ninja' and slot in (5, 6):
            layers.insert(0, 'npc/' + part)
        gear = record['equipment'][slot] = dict(npc='layers/'+layers[0], player='layers/'+part)
        if len(layers) > 1 and slot == 6:
            gear['firstFrames'] = [0, 3, 6, 9, 12, 24, 21, 18]
        for layer in layers:
            folder = dest / 'layers' / layer
            folder.mkdir(parents=True)
            for i in range(27 if 'firstFrames' in gear else 18):
                src = fit / layer / f'{i:02d}.png'
                if png_size(src) != ([84, 102] if 15 <= i <= 17 else [64, 102]):
                    raise ValueError(src)
                shutil.copyfile(src, folder/src.name)
    # These composites are inspection aids. Only use the modular layers for equipment.
    def samples(pattern, name):
        files = []
        for i in range(3):
            file = f'preview/{name}-{i}.png'
            shutil.copyfile(fit / pattern.format(i), dest / file)
            files.append(file)
        return files
    (dest/'preview').mkdir()
    for i, view in enumerate(VIEWS):
        files = samples(f'npc-{i}-{{}}.png', view)
        record['views'][view] = dict(idle=files[0], walk=files, order=CYCLE, ms=[200]*4)
    label = {'ninja':'Shuriken throw', 'samurai':'Greatsword', 'temple-caster':'Combat fit'}[key]
    for i, side in enumerate(['right', 'left']):
        files = samples(f'combat-{i}-{{}}-{variant}.png', 'combat-'+side)
        record['actions'].append(dict(name=label, direction=side, frames=files,
                                      order=CYCLE, ms=[640, 60, 160, 140]))


def creature(dest, record, jobs):
    key = dest.name
    kappa = 'kappa' in key
    fox = key == 'kyubi-no-kitsune'
    suffix = {'kyubi-no-kitsune': '-white-classic', 'raiju': '-wolf-classic'}.get(key, '-classic')
    if key == 'tanuki':
        record.update(animationStatus='complete', hostile=False)
    if key == 'raiju':
        record['animationStatus'] = 'complete'
        record['combatProfiles'] = {
            'original': {
                'primary': 'Bite', 'special': 'Thunder Claw',
                'chain': {
                    'maxJumps': 4, 'requiresAnotherPlayer': True,
                    'allowImmediateRepeat': False, 'allowReturn': True,
                    'travelEffect': 'separate',
                },
            },
        }
    if fox:
        record['animationStatus'] = 'complete'
        record['combatProfiles'] = {
            'original': {
                'primary': 'Foxfire', 'special': 'Illusion',
                'maxTargets': 9, 'maxHitsPerTarget': 1, 'radiusTiles': 3,
            },
            'copy': {
                'primary': 'Foxfire', 'special': None,
                'maxTargets': 1, 'maxHitsPerTarget': 1, 'damage': 'reduced',
            },
        }
    folder = HERE.parent/key if kappa else HERE/key
    rev = KAPPA if kappa else git('log', '-1', '--format=%H', '--', str(folder)).decode().strip()
    offset = [0, 0]
    if key.startswith('oni-'):
        offset = [20, 36]
    elif 'tengu' in key:
        offset = [3, 6]
    elif key == 'raiju':
        offset = [4, 0]
    record.update(revision=rev, views={}, mirror=dict(zip(VIEWS[5:], VIEWS[3:0:-1])),
                  combatIdleOffset=offset)
    (dest/'masters').mkdir()
    (dest/'frames').mkdir()

    def export(stem, label, count):
        master = f'masters/{stem}.aseprite'
        (dest/master).write_bytes(git('show', f'{rev}:{folder.relative_to(ROOT)}/{stem}.aseprite'))
        prefix = 'frames/' + label + '-'
        jobs.append((dest/master, dest/prefix, count))
        return master, [prefix+str(i)+'.png' for i in range(count)]

    for view in VIEWS[:5]:
        stem = view + ('-walk-classic' if kappa else suffix+'-walk')
        master, walk = export(stem, view, 3)
        info = record['views'][view] = dict(idle=walk[1], walk=walk, order=CYCLE,
                                          ms=[160 if kappa or fox or key in ('raiju', 'tanuki') else 170]*4, walkMaster=master)
        if not kappa or view=='front':
            idle, frames = export(view+suffix, view+'-idle', 1)
            info.update(idleMaster=idle, idle=frames[0])
    for name in MONSTERS[key][2]:
        count = 4 if name=='cross-slash' else 3
        master, frames = export(name+suffix, name, count)
        action = dict(name=name.replace('-', ' ').title(), direction='right',
                      frames=frames, order=list(range(count)), master=master)
        if key == 'raiju':
            action['hitFrame'] = {'bite': 1, 'thunder-claw': 2}[name]
        record['actions'].append(action)


def export_all(work, jobs):
    path = work/'poses.txt'
    path.write_text(''.join(f'{p}\t{dst}\t{n}\n' for p,dst,n in jobs))
    subprocess.run(['aseprite','-b','--script-param','jobs='+str(path),
                    '--script',str(HERE/'export-poses.lua')], check=True)
    times = {}
    for row in Path(str(path)+'.tsv').read_text().splitlines():
        dst, width, height, durations = row.split('\t')
        times[dst+'0.png'] = list(map(int,durations.split(',')))
    if len(times) != len(jobs):
        raise ValueError('Some masters were skipped')
    return times


def finalize(dest, record, times):
    key = dest.name
    for v in record['views'].values():
        sizes = [png_size(dest/f) for f in v['walk']+[v['idle']]]
        if any(size != sizes[0] for size in sizes):
            raise ValueError(f'{dest} has a mismatched pose')
        v['canvas'] = sizes[0]
        if key in MONSTERS:
            same = (dest/v['walk'][1]).read_bytes() == (dest/v['idle']).read_bytes()
            if same == (key == 'kyubi-no-kitsune'):
                raise ValueError(f'{dest} idle mismatch')
    for act in record['actions']:
        sizes = [png_size(dest/f) for f in act['frames']]
        if any(size != sizes[0] for size in sizes):
            raise ValueError(f'{dest} combat canvas mismatch')
        act['canvas'] = sizes[0]
        if key in MONSTERS:
            act['ms'] = times[str(dest/act['frames'][0])]
        if len(act['order']) != len(act['ms']) or min(act['ms']) <= 0:
            raise ValueError(f'{dest} invalid timing')
    if key in MONSTERS:
        record['combatPivotX'] = record['views']['right']['canvas'][0] // 2 + record['combatIdleOffset'][0]
        record['walkPivotX'] = record['views']['right']['canvas'][0] // 2
    (dest/'animations.json').write_text(json.dumps(record, indent=2, ensure_ascii=False)+'\n')
    section = (MONSTERS | OUTFITS)[key][1]
    blocks = re.split(r'(?m)^#{2,} ', PLAN.read_text())
    selected = [b for b in blocks if b.startswith(section)]
    if not selected:
        raise ValueError(section)
    text = '\n'.join(selected)
    text = re.sub(r'\[([^]]+)\]\([^)]+\)', r'\1', text)
    (dest/'design.txt').write_text(record['name']+'\n'+NOTES[key]+'\n\n'+text.strip()+'\n', encoding='utf-8-sig')


def make_zip(folder, archive):
    files = sorted(p for p in folder.rglob('*') if p.is_file())
    with zipfile.ZipFile(archive, 'x', zipfile.ZIP_DEFLATED) as out:
        for p in files:
            out.write(p, p.relative_to(folder.parent))
    with zipfile.ZipFile(archive) as check:
        if check.testzip() or len(check.namelist()) != len(files):
            raise ValueError(archive)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--run', required=True, help='New directory name under output/art/japanese-region')
    parser.add_argument('--fits', type=Path, help='Reuse a successful build-outfits.sh build directory')
    args = parser.parse_args()
    if not re.fullmatch(r'[\w-]+',args.run):
        parser.error('Use a single directory name')
    base = Path(subprocess.check_output(['python3','scripts/workspace-layout.py','path',
                'art','japanese-region','--mkdir'],cwd=ROOT,text=True).strip())
    work = base/args.run
    work.mkdir()
    build = args.fits.resolve() if args.fits else work/'build'
    if not args.fits:
        subprocess.run(['bash',HERE/'build-outfits.sh',build],cwd=ROOT,check=True)
    gallery = work/'Japanese Region NPCs'
    gallery.mkdir()
    jobs, roster = [], []
    for key, spec in (OUTFITS | MONSTERS).items():
        dest = gallery/key
        dest.mkdir()
        record = dict(id=key, name=spec[0], notes=NOTES[key], actions=[])
        if key in OUTFITS:
            outfit(build,dest,record)
        else:
            creature(dest,record,jobs)
        roster.append(record)
    times = export_all(work, jobs)
    singles = work/'individual'
    singles.mkdir()
    template = (HERE/'viewer.html').read_text()
    for r in roster:
        folder = gallery/r['id']
        finalize(folder,r,times)
        data = json.dumps([r],ensure_ascii=False)
        (folder/'index.html').write_text(template.replace('@ROSTER@',data))
        make_zip(folder,singles/(r['id']+'.zip'))
    (gallery/'index.html').write_text(template.replace('@ROSTER@', json.dumps(roster,ensure_ascii=False)))
    index = {r['id']:r['id']+'/animations.json' for r in roster}
    (gallery/'catalog.json').write_text(json.dumps(index,indent=2)+'\n')
    (gallery/'README.txt').write_text((HERE/'package-notes.txt').read_text())
    sums = [hashlib.sha256(p.read_bytes()).hexdigest()+'  '+str(p.relative_to(gallery))
            for p in sorted(gallery.rglob('*')) if p.is_file()]
    (gallery/'SHA256SUMS').write_text('\n'.join(sums)+'\n')
    make_zip(gallery,work/'Japanese Region NPCs.zip')
    print(f'{len(roster)} NPCs, {len(jobs)} Aseprite masters, {len(sums)} files verified')
    print(gallery/'index.html')


if __name__ == '__main__':
    main()
