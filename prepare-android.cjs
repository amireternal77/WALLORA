const fs = require('fs');
const path = require('path');
const root = process.cwd();
const src = path.join(root, 'index.html');
if (!fs.existsSync(src)) throw new Error('index.html در ریشه مخزن پیدا نشد.');
const www = path.join(root, 'www');
fs.mkdirSync(www, {recursive:true});
let html = fs.readFileSync(src, 'utf8');
if (!html.includes('wallora-native.js')) {
  html = html.replace('</body>', '<script src="./wallora-native.js"></script>\n</body>');
}
fs.writeFileSync(path.join(www, 'index.html'), html);
fs.copyFileSync(path.join(root, 'native', 'wallora-native.js'), path.join(www, 'wallora-native.js'));
console.log('WALLORA web files prepared.');
