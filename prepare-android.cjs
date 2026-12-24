const fs = require('fs');
const path = require('path');
const esbuild = require('esbuild');

async function prepare() {
    const root = process.cwd();

    const indexFile = path.join(root, 'index.html');
    const nativeFile = path.join(root, 'wallora-native.js');
    const wwwDir = path.join(root, 'www');

    if (!fs.existsSync(indexFile)) {
        throw new Error('فایل index.html پیدا نشد.');
    }

    if (!fs.existsSync(nativeFile)) {
        throw new Error('فایل wallora-native.js پیدا نشد.');
    }

    fs.mkdirSync(wwwDir, { recursive: true });

    let html = fs.readFileSync(indexFile, 'utf8');

    // حذف تگ‌های قبلی افزونه برای جلوگیری از تکرار
    html = html.replace(
        /<script[^>]*wallora-native\.js[^>]*><\/script>/gi,
        ''
    );

    const scriptTag =
        '<script src="./wallora-native.js" defer></script>';

    if (!html.includes('</body>')) {
        throw new Error('تگ بسته شدن body در index.html پیدا نشد.');
    }

    html = html.replace(
        '</body>',
        scriptTag + '\n</body>'
    );

    fs.writeFileSync(
        path.join(wwwDir, 'index.html'),
        html,
        'utf8'
    );

    // تبدیل کد افزونه به فایل قابل اجرای مرورگر
    await esbuild.build({
        entryPoints: [nativeFile],
        bundle: true,
        platform: 'browser',
        format: 'iife',
        target: ['es2017'],
        outfile: path.join(wwwDir, 'wallora-native.js')
    });

    console.log('WALLORA Android files prepared successfully.');
}

prepare().catch(error => {
    console.error(error);
    process.exit(1);
});
