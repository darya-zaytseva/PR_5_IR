package org.example;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.concurrent.ThreadPoolExecutor;
/**
 * Отладочный класс для мониторинга состояния системы загрузки.
 */
public class SystemMonitor implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(SystemMonitor.class);
    private final ThreadPoolExecutor executor;
    public SystemMonitor(ThreadPoolExecutor executor) {
        this.executor = executor;
    }
    @Override
    public void run() {
        log.debug("Фоновый монитор отладки запущен.");
        try {
            while (!executor.isShutdown()) {
                // Вывод отладочной информации в логи
                log.debug("[DEBUG-INFO] Активных потоков: {}, Задач в очереди: {}, Завершено задач: {}/{}",
                        executor.getActiveCount(),
                        executor.getQueue().size(),
                        executor.getCompletedTaskCount(),
                        executor.getTaskCount());
                Thread.sleep(3000);
            }
        } catch (InterruptedException e) {
            log.debug("Монитор отладки остановлен.");
            Thread.currentThread().interrupt();
        }
    }
}