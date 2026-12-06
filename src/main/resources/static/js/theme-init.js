(function () {
  try {
    var saved = localStorage.getItem('ax-theme');
    if (saved) {
      document.documentElement.setAttribute('data-bs-theme', saved);
    }
  } catch (e) { /* storage can be unavailable; fall back to light */ }
})();
