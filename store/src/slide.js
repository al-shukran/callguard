// Puts the capture named by <div class="shot" data-raw="..."> into the locked phone frame.
// The status bar markup is that of the frame's frame.html, unchanged.
const statusBar = '<div class="sb"><span class="clk">12:34</span><svg viewBox="0 0 85 14" aria-hidden="true"><rect x="0" y="8.1" width="2.4" height="5.9" rx="1.2"/><rect x="5.3" y="5" width="2.4" height="9" rx="1.2"/><rect x="11.2" y="2" width="2.4" height="12" rx="1.2"/><rect x="16.4" y="0" width="2.4" height="14" rx="1.2"/><g transform="translate(27.6 0)"><circle cx="8.2" cy="12.5" r="1.45"/><g fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M5.98 9.66A3.6 3.6 0 0 1 10.42 9.66"/><path d="M3.64 6.67A7.4 7.4 0 0 1 12.76 6.67"/><path d="M1.18 3.52A11.4 11.4 0 0 1 15.22 3.52"/></g></g><rect x="52.8" y="0" width="27.8" height="14" rx="3.6"/><rect x="82.1" y="3.6" width="2.5" height="6.8" rx="1.1" opacity=".7"/></svg></div>';
const shot = document.querySelector('.shot');
shot.outerHTML = `<div class="ph day"><div class="shell"><div class="screen">
  <div class="scr ${shot.dataset.wash || ''}">${statusBar}
    <div class="app"><img src="../raw/${shot.dataset.raw}.png" alt=""></div>
    <div class="fill"></div>
    <div class="navs"></div>
  </div>
</div></div></div>`;
