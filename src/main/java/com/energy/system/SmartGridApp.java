package com.energy.system;

import javax.swing.*; //UI
import java.awt.*; // UI Graphics
import java.nio.charset.StandardCharsets; //Текст в цифры
import java.security.MessageDigest; //SHA 256
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// 1. КЛАСС ТРАНЗАКЦИИ (Данные об обмене энергией)
class Transaction {
    String sender;
    String receiver;
    double amount;

    public Transaction(String sender, String receiver, double amount) {
        this.sender = sender;
        this.receiver = receiver;
        this.amount = amount;
    }

    @Override
    public String toString() {
        return sender + "->" + receiver + ":" + amount + "kWh";
    }
}

// 2. КЛАСС БЛОКА (Цепочка)
class Block {
    public String hash;
    public String previousHash;
    public List<Transaction> transactions;
    public long timeStamp;
    public boolean isCorrupted = false;

    public Block(String previousHash, List<Transaction> transactions) {
        this.previousHash = previousHash;
        this.transactions = new ArrayList<>(transactions);
        this.timeStamp = System.currentTimeMillis();
        this.hash = calculateHash();
    }

    // SHA-256
    public String calculateHash() {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            // Объединяем всё содержимое блока в одну строку для хэширования
            String input = previousHash + Long.toString(timeStamp) + transactions.toString();

            // .getBytes превращает текст в байты, а .digest перемешивает их по алгоритму SHA-256
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));

            // Результат работы SHA-256 — это набор кривых байтов.
            // Этот цикл превращает их в красивую шестнадцатеричную строку (Hex-строку).
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            // Возвращаем итоговый 64-символьный хэш
            return hexString.toString();

        } catch (Exception e) {
            return "err_hash";
        }
    }
}

// 3. ГЛАВНОЕ ПРИЛОЖЕНИЕ (GUI)
public class SmartGridApp extends JFrame {
    private List<Block> chain = new ArrayList<>(); // Цепочка
    private List<Transaction> pendingTransactions = new ArrayList<>(); // Очередь (Мемпул)

    private JPanel chainPanel;
    private JTextArea logArea;
    private JLabel statusLabel;
    private Random rnd = new Random();

    public SmartGridApp() {
        setTitle("Smart Grid Blockchain System");
        setSize(1200, 750);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        // Генезис блок (создаем вручную при старте)
        List<Transaction> genesisTx = new ArrayList<>();
        genesisTx.add(new Transaction("System", "Grid", 0.0));
        chain.add(new Block("0000000000000000", genesisTx));

        // Панель управления
        JPanel controlPanel = new JPanel();
        JButton btnManual = new JButton("Ввести вручную");
        JButton btnAuto = new JButton("Авто-генерация 3 TX");
        JButton btnAttack = new JButton("Взломать блок");
        JButton btnValidate = new JButton("Проверить цепь");
        statusLabel = new JLabel(" В очереди: 0/3 ");
        statusLabel.setForeground(Color.BLUE);

        controlPanel.add(btnManual);
        controlPanel.add(btnAuto);
        controlPanel.add(btnAttack);
        controlPanel.add(btnValidate);
        controlPanel.add(statusLabel);
        add(controlPanel, BorderLayout.NORTH);

        // Холст для рисования
        chainPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                drawChain(g);
            }
        };
        chainPanel.setBackground(new Color(20, 20, 25));
        chainPanel.setPreferredSize(new Dimension(5000, 450));
        add(new JScrollPane(chainPanel), BorderLayout.CENTER);

        // Консоль логов
        logArea = new JTextArea(10, 50);
        logArea.setBackground(Color.BLACK);
        logArea.setForeground(new Color(0, 255, 100));
        add(new JScrollPane(logArea), BorderLayout.SOUTH);

        // --- ЛОГИКА КНОПОК ---

        // 1. Ручной ввод (ПОЛНЫЙ: Отправитель, Получатель, Сумма)
        btnManual.addActionListener(e -> {
            // Создаем текстовые поля для ввода
            JTextField fromField = new JTextField("Meter_" + (rnd.nextInt(90)+10));
            JTextField toField = new JTextField("Meter_" + (rnd.nextInt(90)+10));
            JTextField amountField = new JTextField();

            // Создаем панель с полями ввода для диалогового окна
            Object[] message = {
                    "Отправитель (ID счетчика):", fromField,
                    "Получатель (ID соседа):", toField,
                    "Энергия кВт (Макс 50):", amountField
            };

            // Показываем окно с кнопками OK и Cancel
            int option = JOptionPane.showConfirmDialog(null, message, "Новая транзакция", JOptionPane.OK_CANCEL_OPTION);

            if (option == JOptionPane.OK_OPTION) {
                try {
                    String s = fromField.getText();
                    String r = toField.getText();
                    double val = Double.parseDouble(amountField.getText());

                    // ПРОВЕРКА 1: Пустые поля
                    if (s.isEmpty() || r.isEmpty()) {
                        logArea.append("[!] Ошибка: Поля отправителя/получателя не могут быть пустыми.\n");
                        return;
                    }

                    // ПРОВЕРКА 2: Детекция аномалий (Оракул)
                    if (val > 50 || val <= 0) {
                        logArea.append("[!] Оракул: Аномалия! Значение " + val + " отклонено системой безопасности.\n");
                    } else {
                        // Если всё ок — отправляем в мемпул
                        addTxToMempool(new Transaction(s, r, val));
                    }
                } catch (Exception ex) {
                    logArea.append("[!] Ошибка: В поле энергии нужно ввести число.\n");
                }
            }
        });

        // 2. Авто-генерация
        btnAuto.addActionListener(e -> {
            logArea.append("[СИСТЕМА] Генерируем 3 транзакции...\n");
            for (int i = 0; i < 3; i++) {
                String s = "Meter_" + (rnd.nextInt(90)+10);
                String r = "Meter_" + (rnd.nextInt(90)+10);
                double amt = Math.round((1.0 + rnd.nextDouble() * 30.0) * 10.0) / 10.0;
                addTxToMempool(new Transaction(s, r, amt));
            }
        });

        // 3. Взлом
        btnAttack.addActionListener(e -> {
            try {
                // 1. Спрашиваем номер блока
                String bStr = JOptionPane.showInputDialog("Введите номер блока для взлома (0-" + (chain.size()-1) + "):");
                if (bStr == null) return; // Если нажали "Отмена"
                int bIdx = Integer.parseInt(bStr);

                // Проверка существования блока
                if (bIdx < 0 || bIdx >= chain.size()) {
                    logArea.append("[!] Ошибка: Блока с таким номером не существует.\n");
                    return;
                }

                // 2. Спрашиваем номер транзакции внутри этого блока
                int maxTxIdx = chain.get(bIdx).transactions.size() - 1;
                String tStr = JOptionPane.showInputDialog("Номер транзакции внутри блока (0-" + maxTxIdx + "):");
                if (tStr == null) return;
                int tIdx = Integer.parseInt(tStr);

                // 3. Спрашиваем НОВОЕ значение (какую цифру нарисовать)
                String newValStr = JOptionPane.showInputDialog("Введите ПОДДЕЛЬНОЕ значение кВт:");
                if (newValStr == null) return;
                double newVal = Double.parseDouble(newValStr);

                // 4. Проводим атаку (подменяем данные в памяти)
                Transaction target = chain.get(bIdx).transactions.get(tIdx);
                double oldVal = target.amount;
                target.amount = newVal;

                // 5. Логируем результат
                logArea.append("[ATTACK] Взлом! Блок #" + bIdx + ", транзакция №" + tIdx +
                        ": значение подменено (" + oldVal + " -> " + newVal + ")\n");

                // Перерисовываем экран (блок еще зеленый, пока не нажали проверку)
                repaint();

            } catch (Exception ex) {
                logArea.append("[!] Ошибка: Вводите только целые числа для индексов и числа для энергии.\n");
            }
        });

        // 4. Валидация
        btnValidate.addActionListener(e -> {
            boolean isSafe = true;

            // Начинаем проверку с самого первого блока (индекс 0)
            for (int i = 0; i < chain.size(); i++) {
                Block curr = chain.get(i);

                // ПРОВЕРКА 1: Не изменились ли данные внутри самого блока?
                // Сверяем записанный хэш с тем, что получается из текущих данных
                if (!curr.hash.equals(curr.calculateHash())) {
                    curr.isCorrupted = true; // Красим блок в красный
                    isSafe = false;
                    logArea.append("[!!!] ОБНАРУЖЕН ВЗЛОМ ДАННЫХ В БЛОКЕ #" + i + "\n");
                }

                // ПРОВЕРКА 2: Не разорвана ли связь с прошлым блоком?
                // (Проверяем только если блок не первый)
                if (i > 0) {
                    Block prev = chain.get(i - 1);
                    if (!curr.previousHash.equals(prev.hash)) {
                        curr.isCorrupted = true;
                        isSafe = false;
                        logArea.append("[!!!] РАЗРЫВ СВЯЗИ: Блок #" + i + " не верит блоку #" + (i-1) + "\n");
                    }
                }
            }

            if (isSafe) {
                logArea.append("[OK] Целостность цепи подтверждена. Все блоки чисты.\n");
            }
            repaint(); // Обновить картинку
        });
    }

    /**
     * ЛОГИКА МЕМПУЛА:
     * Мемпул (Memory Pool) — временное хранилище, где транзакции ждут своей очереди,
     * прежде чем попасть в блокчейн.
     */
    private void addTxToMempool(Transaction tx) {
        // 1. Добавляем новую транзакцию в список ожидания (pendingTransactions)
        pendingTransactions.add(tx);

        // 2. Выводим сообщение в консоль программы, чтобы пользователь видел активность
        logArea.append(" -> Транзакция от " + tx.sender + " добавлена в очередь ожидания\n");

        // 3. ПРОВЕРКА ПОРОГА: Если в очереди накопилось 3 транзакции — пора выпускать новый блок
        if (pendingTransactions.size() >= 3) {
            // А. Находим последний блок, который уже есть в цепочке
            Block last = chain.get(chain.size() - 1);

            // Б. Создаем НОВЫЙ блок.
            // В него передаем ХЭШ последнего блока (для связи) и СПИСОК из 3-х накопленных транзакций
            Block newBlock = new Block(last.hash, pendingTransactions);

            // В. Добавляем этот новенький блок в общую цепочку (ledger)
            chain.add(newBlock);

            // Г. Сообщаем пользователю, что блок "запечатан" и записан
            logArea.append("[BLOCK] Сформирован Блок #" + (chain.size() - 1) + ". Данные защищены хэшем.\n");

            // Д. ОЧИЩАЕМ ОЧЕРЕДЬ: После того как транзакции попали в блок, мемпул должен стать пустым для новых записей
            pendingTransactions.clear();
        }

        // 4. Обновляем текст на счетчике вверху экрана (например, "В очереди: 1/3")
        statusLabel.setText(" В очереди: " + pendingTransactions.size() + "/3 ");

        // 5. Вызываем перерисовку экрана, чтобы новый блок мгновенно появился в окне программы
        repaint();
    }

    // Отрисовка
    private void drawChain(Graphics g) {
        int x = 30;
        Graphics2D g2 = (Graphics2D) g;
        for (int i = 0; i < chain.size(); i++) {
            Block b = chain.get(i);
            g2.setColor(b.isCorrupted ? new Color(150, 0, 0) : new Color(40, 60, 80));
            g2.fillRoundRect(x, 50, 240, 180, 20, 20);
            g2.setColor(Color.WHITE);
            g2.drawRoundRect(x, 50, 240, 180, 20, 20);
            g2.drawString("БЛОК #" + i, x + 10, 75);
            int ty = 95;
            for(int j=0; j<b.transactions.size(); j++) {
                g2.drawString(j + ". " + b.transactions.get(j).toString(), x + 10, ty);
                ty += 20;
            }
            // Безопасный вывод хэша (проверка длины)
            String h = b.hash.length() > 18 ? b.hash.substring(0, 18) : b.hash;
            g2.setColor(Color.GRAY);
            g2.drawString("Hash: " + h + "..", x + 10, 170);
            if (i < chain.size() - 1) g2.drawLine(x+240, 140, x+270, 140);
            x += 270;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new SmartGridApp().setVisible(true));
    }
}