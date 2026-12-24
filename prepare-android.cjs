const fs = require('fs');
const path = require('path');

const root = process.cwd();
const indexFile = path.join(root, 'index.html');
const nativeFile = path.join(root, 'wallora-native.js');
const wwwDir = path.join(root, 'www');

if (!fs.existsSync(indexFile)) {
    throw new Error('index.html پیدا نشد.');
}

if (!fs.existsSync(nativeFile)) {
    throw new Error('wallora-native.js پیدا نشد.');
}

fs.mkdirSync(wwwDir, { recursive: true });

let html = fs.readFileSync(indexFile, 'utf8');

const scriptTag = '<script src="./wallora-native.js"></script>';

if (!html.includes(scriptTag)) {
    html = html.replace(
        '</body>',
        scriptTag + '\n</body>'
    );
}

fs.writeFileSync(
    path.join(wwwDir, 'index.html'),
    html
);

fs.copyFileSync(
    nativeFile,
    path.join(wwwDir, 'wallora-native.js')
);

console.log('WALLORA files prepared successfully.');
