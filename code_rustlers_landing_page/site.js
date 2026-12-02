// Add Stillword's verified App Store URL here to activate every download button.
const APP_STORE_URL = "https://apps.apple.com/in/app/stillword-scroll-the-bible/id6836315119";

document.querySelectorAll('[data-year]').forEach(element => {
  element.textContent = new Date().getFullYear();
});

if (APP_STORE_URL) {
  try {
    const destination = new URL(APP_STORE_URL);
    if (destination.protocol === 'https:' && destination.hostname === 'apps.apple.com') {
      document.querySelectorAll('[data-download]').forEach(button => {
        const link = document.createElement('a');
        link.className = button.className;
        link.href = destination.href;
        link.setAttribute('aria-label', 'Download Stillword on the App Store');
        while (button.firstChild) link.appendChild(button.firstChild);
        button.replaceWith(link);
      });
    }
  } catch {
    // Leave download controls inactive if the configured URL is malformed.
  }
}
