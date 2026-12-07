(function () {
  'use strict';
  var modalEl = document.getElementById('confirmModal');
  if (!modalEl) { return; }
  var form = document.getElementById('confirmForm');
  var title = document.getElementById('confirmTitle');
  var text = document.getElementById('confirmText');
  var button = document.getElementById('confirmButton');

  document.querySelectorAll('[data-confirm-action]').forEach(function (el) {
    el.addEventListener('click', function () {
      var action = el.getAttribute('data-confirm-action');
      var message = el.getAttribute('data-confirm-text') || 'Are you sure?';
      form.setAttribute('action', action);
      if (window.bootstrap && bootstrap.Modal) {
        title.textContent = el.getAttribute('data-confirm-title') || 'Please confirm';
        text.textContent = message;
        button.textContent = el.getAttribute('data-confirm-button') || 'Confirm';
        button.className = 'btn ' + (el.getAttribute('data-confirm-style') || 'btn-danger');
        button.disabled = false;
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
      } else if (window.confirm(message)) {
        form.submit();
      }
    });
  });
})();
