// Apply the Ice Fiend hide mask to the same native bases as the six Slayer sets.
const {execFileSync} = require('node:child_process');
const path = require('node:path');
const assert = require('node:assert/strict');
const bases = path.resolve(__dirname, '../../slayer-items');
const items = path.resolve(__dirname, '../../../runtime/sprites/items/inventory-ground');
for (const slot of ['leather', 'coif', 'gloves', 'boots', 'chaps', 'cuirass']) {
    const tanned = slot === 'leather';
    const input = path.join(bases, tanned ? 'hide-leather-bases/hide-leather.png' : 'leather-bases/' + slot + '.png');
    const output = path.join(items, tanned ? 'resources' : 'armor', 'ice-fiend-' + slot + '.png');
    const pixels = execFileSync('ffmpeg', ['-v','error','-i',input,'-f','rawvideo','-pix_fmt','rgba','-']);
    assert.equal(pixels.length, 48 * 32 * 4);
    const tint = [0x75, 0xdc, 0xed].map(v => tanned ? Math.round(v * 0.8) : v);
    for (let i = 0; i < pixels.length; i += 4) {
        const v = pixels[i];
        if (pixels[i+3] && v === pixels[i+1] && v === pixels[i+2])
            for (let c = 0; c < 3; c++) pixels[i+c] = v * tint[c] >> 8;
    }
    execFileSync('ffmpeg', ['-v','error','-y','-f','rawvideo','-pix_fmt','rgba','-s','48x32','-i','-','-frames:v','1',output], {input:pixels});
}
