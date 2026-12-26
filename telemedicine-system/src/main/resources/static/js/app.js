// Переключатель темы
document.querySelector('[data-theme-toggle]')?.addEventListener('click', () => {
    const next = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
    document.documentElement.dataset.theme = next;
    localStorage.setItem('theme', next);
});

// Подтверждение необратимых действий: <form data-confirm="Текст вопроса">
document.addEventListener('submit', event => {
    const question = event.target.dataset.confirm;
    if (question && !confirm(question)) {
        event.preventDefault();
    }
});

// Повторное нажатие, пока форма отправляется, не создаёт второй заказ или запись
document.addEventListener('submit', event => {
    if (event.defaultPrevented) return;
    if (event.target.dataset.sending) {
        event.preventDefault();
        return;
    }
    event.target.dataset.sending = 'true';
});
// Кнопка «Назад» может вернуть страницу в том же состоянии: формы снова должны работать
window.addEventListener('pageshow', () => {
    document.querySelectorAll('form[data-sending]').forEach(form => delete form.dataset.sending);
});

// Поля врача видны, только когда выбрана роль «Врач»
const roleSelect = document.querySelector('[data-role-select]');
if (roleSelect) {
    const doctorFields = document.querySelector('[data-doctor-fields]');
    const update = () => { doctorFields.hidden = roleSelect.value !== 'DOCTOR'; };
    roleSelect.addEventListener('change', update);
    update();
}
