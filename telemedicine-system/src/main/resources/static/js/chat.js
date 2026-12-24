const POLL_INTERVAL_MS = 3000;

const chat = document.getElementById('chat');
const list = document.getElementById('chat-messages');
const form = document.getElementById('chat-form');
const input = document.getElementById('chat-input');
const status = document.getElementById('chat-status');
const url = chat.dataset.url;
const csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;
const csrfToken = document.querySelector('meta[name="_csrf"]').content;

let lastId = 0;
let loading = null;

function render(message) {
    const item = document.createElement('li');
    item.className = message.mine ? 'message message--mine' : 'message';
    // textContent, а не innerHTML: текст собеседника не должен исполняться как разметка
    const text = document.createElement('p');
    text.textContent = message.text;
    const time = document.createElement('time');
    time.dateTime = message.sentAt;
    time.textContent = new Date(message.sentAt).toLocaleString('ru-RU',
        {day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit'});
    item.append(text, time);
    list.append(item);
}

async function fetchNew() {
    const response = await fetch(`${url}?after=${lastId}`, {headers: {Accept: 'application/json'}});
    if (response.redirected) {
        location.reload(); // сессия закончилась: сервер вернул страницу входа
        return;
    }
    if (!response.ok) throw new Error(response.status);
    const messages = await response.json();
    messages.forEach(render);
    if (messages.length) {
        lastId = messages[messages.length - 1].id;
        list.scrollTop = list.scrollHeight;
    }
    document.getElementById('chat-empty').hidden = lastId > 0;
    status.textContent = '';
}

// Одновременно идёт только один запрос, поэтому сообщения не дублируются
function refresh() {
    loading ??= fetchNew()
        .catch(() => { status.textContent = 'Нет связи с сервером, пробуем снова'; })
        .finally(() => { loading = null; });
    return loading;
}

form.addEventListener('submit', async event => {
    event.preventDefault();
    const text = input.value.trim();
    if (!text) return;
    const button = form.querySelector('button');
    button.disabled = true;
    try {
        const response = await fetch(url, {
            method: 'POST',
            headers: {[csrfHeader]: csrfToken},
            body: new URLSearchParams({text})
        });
        if (!response.ok) {
            const problem = await response.json().catch(() => ({}));
            throw new Error(problem.detail || 'Сообщение не отправлено, попробуйте ещё раз');
        }
        input.value = '';
        await loading;
        await refresh();
    } catch (error) {
        status.textContent = error instanceof TypeError ? 'Нет связи с сервером, сообщение не отправлено' : error.message;
    } finally {
        button.disabled = false;
        input.focus();
    }
});

refresh();
setInterval(() => { if (!document.hidden) refresh(); }, POLL_INTERVAL_MS);
