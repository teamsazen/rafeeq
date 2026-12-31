// The full moon's face for both apps: its seas, craters and rays, drawn from noise and not from a
// photograph. The apps light it for each night (MoonPicture.kt, MoonPicture.swift).
// Run: node scripts/moon.js   (needs ImageMagick)
const { writeFileSync, mkdirSync, rmSync } = require('fs'), { execFileSync } = require('child_process'), path = require('path');
const R = 150, n = R * 2, root = path.join(__dirname, '..'), out = Buffer.alloc(n * n);
const cl = (x, a = 0, b = 1) => Math.min(b, Math.max(a, x)), lerp = (a, b, t) => a + (b - a) * t, soft = x => x * x * (3 - 2 * x);
const hash = (x, y, k) => { const v = Math.sin(x * 127.1 + y * 311.7 + k * 74.7) * 43758.5453; return v - Math.floor(v); };
const noise = (x, y, k) => { const X = Math.floor(x), Y = Math.floor(y), f = soft(x - X), g = soft(y - Y); return lerp(lerp(hash(X, Y, k), hash(X + 1, Y, k), f), lerp(hash(X, Y + 1, k), hash(X + 1, Y + 1, k), f), g); };
const cloud = (x, y, k) => noise(x, y, k) * .5 + noise(x * 2, y * 2, k + 1) * .25 + noise(x * 4, y * 4, k + 2) * .125 + noise(x * 8, y * 8, k + 3) * .07 + noise(x * 16, y * 16, k + 4) * .055;
// Each sea: where it is and how wide. Each crater: the same, and how bright.
const seas = [[-.36, -.38, .3], [.05, -.42, .19], [.3, -.2, .2], [.44, .02, .17], [-.5, .02, .26], [-.28, .3, .2], [.62, -.3, .1], [.3, .2, .12]];
const craters = [[-.12, .74, .05, 1], [-.3, -.02, .035, .8], [-.6, -.16, .03, .7], [.15, .5, .04, .4], [.36, .6, .05, .4], [-.05, .35, .045, .35], [.6, .4, .045, .4], [.2, .02, .03, .4], [-.1, -.72, .04, .4], [.45, -.6, .04, .35], [-.45, .62, .04, .4], [.05, .62, .03, .4]];
for (let j = 0; j < n; j++) for (let i = 0; i < n; i++) {
  const x = (i - R + .5) / R, y = (j - R + .5) / R;
  if (x * x + y * y > 1.02) continue;
  const w = (cloud(x * 3 + 9, y * 3 + 4, 3) - .5) * .34, w2 = (cloud(x * 3 + 2, y * 3 + 8, 9) - .5) * .34;
  let v = .9 + (cloud(x * 7 + 3, y * 7 + 6, 1) - .5) * .34, m = 0;
  for (const [a, b, r] of seas) m = Math.max(m, 1 - soft(cl((Math.hypot(x + w - a, (y + w2 - b) * 1.08) / r - .72) / .5)));
  v -= m * (.27 + .1 * (cloud(x * 9, y * 9, 5) - .5));
  for (const [a, b, r, p] of craters) {
    const d = Math.hypot(x - a, y - b) / r;
    if (d < 1) v += p * .12 * (d > .72 ? 1 : -.9 * (1 - d));
    else if (p > .6) v += Math.pow(Math.abs(Math.sin(Math.atan2(y - b, x - a) * 5.5 + p * 9)), 9) * Math.exp(-(d - 1) * .13) * .13 * p + .08 * Math.exp(-(d - 1) * 1.3);
  }
  // 200 stands for 1, which leaves room for the brightest rims.
  out[j * n + i] = cl(Math.round(v * 200), 0, 255);
}
const pgm = path.join(root, 'moon.pgm'), ios = path.join(root, 'ios/Rafeeq/Assets.xcassets/MoonFace.imageset');
writeFileSync(pgm, Buffer.concat([Buffer.from(`P5 ${n} ${n} 255\n`), out]));
mkdirSync(ios, { recursive: true });
execFileSync('magick', [pgm, '-define', 'webp:lossless=true', path.join(root, 'android/app/src/main/res/drawable-nodpi/moon_face.webp')]);
execFileSync('magick', [pgm, path.join(ios, 'MoonFace.png')]);
writeFileSync(path.join(ios, 'Contents.json'), JSON.stringify({ images: [{ filename: 'MoonFace.png', idiom: 'universal' }], info: { author: 'xcode', version: 1 } }, null, 2) + '\n');
rmSync(pgm);
