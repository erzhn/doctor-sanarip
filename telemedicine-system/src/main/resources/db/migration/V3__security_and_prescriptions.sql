-- Растёт при смене пароля, роли и блокировке: токены API с прежним номером перестают действовать
ALTER TABLE users ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;

-- Рецепт действует ограниченный срок и на заданное число упаковок.
-- Уже выписанные рецепты получают одну упаковку и 30 дней со дня выписки.
ALTER TABLE prescriptions ADD COLUMN quantity INTEGER NOT NULL DEFAULT 1 CHECK (quantity BETWEEN 1 AND 20);
ALTER TABLE prescriptions ADD COLUMN valid_until DATE;
UPDATE prescriptions SET valid_until = CAST(created_at + INTERVAL '30 days' AS DATE);
ALTER TABLE prescriptions ALTER COLUMN valid_until SET NOT NULL;

-- По какому рецепту отпущено лекарство: отсюда считается, сколько упаковок осталось
ALTER TABLE order_items ADD COLUMN prescription_id BIGINT REFERENCES prescriptions (id) ON DELETE SET NULL;
CREATE INDEX idx_order_items_prescription ON order_items (prescription_id);

-- Поиск записей, которые врач не подтвердил вовремя
CREATE INDEX idx_appointments_pending ON appointments (date_time) WHERE status = 'PENDING';
