(function () {
  'use strict';

  // Show any toast messages sent by the server (success, error, warning)
  document.querySelectorAll('.toast').forEach(function (el) {
    if (window.bootstrap) { new bootstrap.Toast(el).show(); }
  });

  // Stop double submissions: disable the button and show a spinner on the first click
  document.querySelectorAll('form[data-once]').forEach(function (form) {
    form.addEventListener('submit', function () {
      var btn = form.querySelector('button[type="submit"]');
      if (!btn) { return; }
      btn.disabled = true;
      var spinner = btn.querySelector('.spinner-border');
      if (spinner) { spinner.classList.remove('d-none'); }
    });
  });
  // Coming back with the Back button must not leave the button locked
  window.addEventListener('pageshow', function (event) {
    if (event.persisted) {
      document.querySelectorAll('form[data-once] button[type="submit"]').forEach(function (btn) {
        btn.disabled = false;
        var spinner = btn.querySelector('.spinner-border');
        if (spinner) { spinner.classList.add('d-none'); }
      });
    }
  });

  // Show or hide a password field
  document.querySelectorAll('[data-toggle-password]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      var input = document.querySelector(btn.getAttribute('data-toggle-password'));
      if (!input) { return; }
      var show = input.type === 'password';
      input.type = show ? 'text' : 'password';
      var icon = btn.querySelector('i');
      if (icon) { icon.className = show ? 'bi bi-eye-slash' : 'bi bi-eye'; }
    });
  });

  // Light and dark theme
  var themeBtn = document.getElementById('themeToggle');
  function syncThemeIcon() {
    if (!themeBtn) { return; }
    var dark = document.documentElement.getAttribute('data-bs-theme') === 'dark';
    themeBtn.innerHTML = dark ? '<i class="bi bi-sun"></i>' : '<i class="bi bi-moon-stars"></i>';
  }
  if (themeBtn) {
    syncThemeIcon();
    themeBtn.addEventListener('click', function () {
      var next = document.documentElement.getAttribute('data-bs-theme') === 'dark' ? 'light' : 'dark';
      document.documentElement.setAttribute('data-bs-theme', next);
      try { localStorage.setItem('ax-theme', next); } catch (e) { /* ignore */ }
      syncThemeIcon();
    });
  }

  // Sidebar on small screens
  var sidebar = document.getElementById('sidebar');
  var toggle = document.getElementById('sidebarToggle');
  if (sidebar && toggle) {
    toggle.addEventListener('click', function () { sidebar.classList.toggle('open'); });
    document.addEventListener('click', function (event) {
      if (sidebar.classList.contains('open') && sidebar.contains(event.target) === false
          && toggle.contains(event.target) === false) {
        sidebar.classList.remove('open');
      }
    });
  }

  // Password strength meter on the change-password page
  var pw = document.getElementById('newPassword');
  var bar = document.getElementById('strengthBar');
  var rules = document.getElementById('passwordRules');
  if (pw && bar && rules) {
    var checks = {
      length: function (v) { return v.length >= 8; },
      lower: function (v) { return /[a-z]/.test(v); },
      upper: function (v) { return /[A-Z]/.test(v); },
      digit: function (v) { return /\d/.test(v); }
    };
    var update = function () {
      var met = 0;
      Object.keys(checks).forEach(function (key) {
        var ok = checks[key](pw.value);
        if (ok) { met++; }
        var li = rules.querySelector('[data-rule="' + key + '"]');
        if (li) {
          li.classList.toggle('ok', ok);
          li.querySelector('i').className = ok ? 'bi bi-check-circle-fill' : 'bi bi-circle';
        }
      });
      var bonus = pw.value.length >= 12 ? 1 : 0;
      var score = Math.min(met + bonus, 5);
      bar.style.width = (score * 20) + '%';
      bar.className = 'ax-strength-bar s' + score;
    };
    pw.addEventListener('input', update);
    update();
  }
})();
