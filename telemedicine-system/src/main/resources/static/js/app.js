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

// Поля врача видны, только когда выбрана роль «Врач»
const roleSelect = document.querySelector('[data-role-select]');
if (roleSelect) {
    const doctorFields = document.querySelector('[data-doctor-fields]');
    const update = () => { doctorFields.hidden = roleSelect.value !== 'DOCTOR'; };
    roleSelect.addEventListener('change', update);
    update();
}
