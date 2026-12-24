import { Capacitor, registerPlugin } from '@capacitor/core';

const Wallpaper = registerPlugin('Wallpaper');

(function () {
    const isNative =
        Capacitor.isNativePlatform &&
        Capacitor.isNativePlatform();

    const bridge = isNative ? Wallpaper : null;

    const $ = id => document.getElementById(id);

    function toast(message) {
        const element = $('toast');

        if (!element) {
            alert(message);
            return;
        }

        element.textContent = message;
        element.classList.add('show');

        setTimeout(() => {
            element.classList.remove('show');
        }, 2600);
    }

    function getImageUrl() {
        const image = $('detailImg');

        if (!image || !image.src) {
            toast('ابتدا یک تصویر انتخاب کنید.');
            return null;
        }

        return image.src;
    }

    function makeButton(label, target) {
        const button = document.createElement('button');

        button.className = 'action';
        button.textContent = label;

        button.addEventListener('click', async () => {
            if (!bridge) {
                toast('این قابلیت فقط در نسخه اندروید فعال است.');
                return;
            }

            const url = getImageUrl();
            if (!url) return;

            button.disabled = true;

            try {
                await bridge.setWallpaper({
                    url: url,
                    target: target
                });

                toast('والپیپر با موفقیت تنظیم شد.');
            } catch (error) {
                toast(
                    error?.message ||
                    'تنظیم والپیپر ناموفق بود.'
                );
            } finally {
                button.disabled = false;
            }
        });

        return button;
    }

    function makeSaveButton() {
        const button = document.createElement('button');

        button.className = 'action';
        button.textContent = 'ذخیره در گالری';

        button.addEventListener('click', async () => {
            if (!bridge) {
                toast('ذخیره در گالری در نسخه اندروید فعال است.');
                return;
            }

            const url = getImageUrl();
            if (!url) return;

            button.disabled = true;

            try {
                await bridge.saveImage({ url: url });
                toast('تصویر در گالری ذخیره شد.');
            } catch (error) {
                toast(
                    error?.message ||
                    'ذخیره تصویر ناموفق بود.'
                );
            } finally {
                button.disabled = false;
            }
        });

        return button;
    }

    function addNativeActions() {
        const actions = document.querySelector('.sheet .actions');

        if (!actions || actions.dataset.nativeReady === '1') {
            return;
        }

        actions.dataset.nativeReady = '1';

        actions.appendChild(
            makeButton('صفحه اصلی', 'home')
        );

        actions.appendChild(
            makeButton('صفحه قفل', 'lock')
        );

        actions.appendChild(
            makeButton('هر دو', 'both')
        );

        actions.appendChild(makeSaveButton());
    }

    function start() {
        addNativeActions();

        const modal = $('modal');

        if (modal) {
            const observer = new MutationObserver(() => {
                addNativeActions();
            });

            observer.observe(modal, {
                attributes: true,
                childList: true,
                subtree: true
            });
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', start);
    } else {
        start();
    }

})();
