(function () {
  const isNative = !!(window.Capacitor && window.Capacitor.isNativePlatform && window.Capacitor.isNativePlatform());
  const bridge = isNative && window.Capacitor.Plugins ? window.Capacitor.Plugins.Wallpaper : null;
  const $ = id => document.getElementById(id);
  function toast(msg) {
    const t = $('toast');
    if (!t) return;
    t.textContent = msg; t.classList.add('show');
    setTimeout(() => t.classList.remove('show'), 2600);
  }
  function addNativeActions() {
    const actions = document.querySelector('.sheet .actions');
    if (!actions || actions.dataset.nativeReady) return;
    actions.dataset.nativeReady = '1';
    const make = (label, target) => {
      const b = document.createElement('button');
      b.className = 'action';
      b.textContent = label;
      b.addEventListener('click', async () => {
        if (!bridge) { toast('این قابلیت فقط در نسخه اندروید فعال است.'); return; }
        const img = $('detailImg');
        if (!img || !img.src) return;
        b.disabled = true;
        try {
          await bridge.setWallpaper({url: img.src, target});
          toast('والپیپر با موفقیت تنظیم شد.');
        } catch (e) { toast((e && e.message) || 'تنظیم والپیپر انجام نشد.'); }
        finally { b.disabled = false; }
      });
      return b;
    };
    const save = document.createElement('button');
    save.className = 'action';
    save.textContent = 'ذخیره در گالری';
    save.addEventListener('click', async () => {
      if (!bridge) { toast('ذخیره در گالری در نسخه اندروید فعال است.'); return; }
      const img = $('detailImg'); if (!img || !img.src) return;
      save.disabled = true;
      try { await bridge.saveImage({url: img.src}); toast('تصویر در گالری ذخیره شد.'); }
      catch (e) { toast((e && e.message) || 'ذخیره تصویر ناموفق بود.'); }
      finally { save.disabled = false; }
    });
    actions.append(make('صفحه اصلی', 'home'), make('صفحه قفل', 'lock'), make('هر دو', 'both'), save);
  }
  const modal = $('modal');
  if (modal) new MutationObserver(addNativeActions).observe(modal, {attributes:true, childList:true, subtree:true});
  document.addEventListener('DOMContentLoaded', addNativeActions);
  setTimeout(addNativeActions, 500);
})();
