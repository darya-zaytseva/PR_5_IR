package org.example;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.*;
import java.net.URL;
import java.nio.channels.Channels;
import java.nio.channels.ReadableByteChannel;
import java.util.*;
import java.util.concurrent.*;
public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);
    private static final String IN_FILE_TXT = "C:\\Users\\MSI 2024\\IdeaProjects\\Pr5is\\inFile.txt";
    private static final String PATH_TO_MUSIC = "music/";
    private static final String PATH_TO_IMAGES = "images/";
    private static final ThreadPoolExecutor executor = (ThreadPoolExecutor) Executors.newFixedThreadPool(5);
    private static final Map<Integer, String> trackToImageMap = new ConcurrentHashMap<>();
    public static void main(String[] args) {
        log.info("Запуск системы... Проверка ресурсов.");
        try {
            new File(PATH_TO_MUSIC).mkdirs();
            new File(PATH_TO_IMAGES).mkdirs();
            // 1. Запуск отладочного монитора
            Thread monitorThread = new Thread(new SystemMonitor(executor), "Debug-Monitor");
            monitorThread.setDaemon(true);
            monitorThread.start();
            // 2. Запуск менеджера загрузок
            Thread downloader = new Thread(Main::downloadMusicAndImages, "Downloader-Manager");
            downloader.start();
            // 3. Запуск пользовательского интерфейса
            runUserInterface();
            downloader.join();
        } catch (Exception e) {
            log.error("Критическая ошибка приложения: ", e);
        } finally {
            executor.shutdown();
            log.info("Приложение закрыто.");
        }
    }
    private static void downloadMusicAndImages() {
        log.info("Начало обработки файла задач: {}", IN_FILE_TXT);
        File file = new File(IN_FILE_TXT);
        if (!file.exists()) {
            log.error("Файл списка (inFile.txt) не найден по пути: {}", IN_FILE_TXT);
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            List<String> musicUrls = new ArrayList<>();
            List<String> imageUrls = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                String url = line.trim();
                if (url.isEmpty()) continue;
                if (url.toLowerCase().contains(".mp3")) musicUrls.add(url);
                else if (url.matches(".*\\.(jpg|png|jpeg|gif).*")) imageUrls.add(url);
            }
            CountDownLatch latch = new CountDownLatch(musicUrls.size() + Math.min(musicUrls.size(), imageUrls.size()));
            for (int i = 0; i < musicUrls.size(); i++) {
                final int id = i + 1;
                // Загрузка музыки
                executor.submit(() -> downloadTask(musicUrls.get(id-1), PATH_TO_MUSIC + "track_" + id + ".mp3", latch));
                // Загрузка картинок и установка связей
                if (i < imageUrls.size()) {
                    String url = imageUrls.get(i);
                    String ext = url.substring(url.lastIndexOf("."));
                    String imgPath = PATH_TO_IMAGES + "image_" + id + ext;
                    trackToImageMap.put(id, imgPath);
                    executor.submit(() -> downloadTask(url, imgPath, latch));
                }
            }
            latch.await();
            log.info("=== ВСЕ ЗАДАЧИ ЗАГРУЗКИ ВЫПОЛНЕНЫ ===");
        } catch (Exception e) {
            log.error("Ошибка в Downloader-Manager: {}", e.getMessage());
        }
    }
    private static void downloadTask(String urlStr, String path, CountDownLatch latch) {
        try (ReadableByteChannel rbc = Channels.newChannel(new URL(urlStr).openStream());
             FileOutputStream fos = new FileOutputStream(path)) {
            fos.getChannel().transferFrom(rbc, 0, Long.MAX_VALUE);
            log.info("Файл сохранен: {}", path);
        } catch (IOException e) {
            log.warn("Сбой загрузки {}: {}", path, e.getMessage());
        } finally {
            latch.countDown();
        }
    }
    private static void runUserInterface() {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            File[] musicFiles = new File(PATH_TO_MUSIC).listFiles((d, n) -> n.endsWith(".mp3"));
            System.out.println("\n-------------------------------------------");
            System.out.println("МУЗЫКА");
            System.out.println("-------------------------------------------");
            if (musicFiles == null || musicFiles.length == 0) {
                System.out.println(" > Список пуст (ожидание загрузки...)");
            } else {
                Arrays.sort(musicFiles, Comparator.comparingInt(f -> extractId(f.getName())));
                for (int i = 0; i < musicFiles.length; i++) {
                    int id = extractId(musicFiles[i].getName());
                    String imgPath = trackToImageMap.get(id);
                    String status = (imgPath != null && new File(imgPath).exists()) ? "[С обложкой ✓]" : "[Без фото]";
                    System.out.printf("%d. %-20s %s\n", i + 1, musicFiles[i].getName(), status);
                }
            }
            System.out.println("-------------------------------------------");
            System.out.println(" 'r' - Обновить | '0' - Выход");
            System.out.print(" Выберите трек: ");
            String input = scanner.nextLine().toLowerCase();
            if (input.equals("0")) break;
            if (input.equals("r")) continue;
            try {
                int idx = Integer.parseInt(input) - 1;
                if (musicFiles != null && idx >= 0 && idx < musicFiles.length) {
                    File track = musicFiles[idx];
                    int id = extractId(track.getName());
                    log.info("Воспроизведение: {}", track.getName());
                    openSystem(track.getAbsolutePath());
                    String imgPath = trackToImageMap.get(id);
                    if (imgPath != null && new File(imgPath).exists()) {
                        System.out.print(" Открыть обложку? (y/n): ");
                        if (scanner.nextLine().equalsIgnoreCase("y")) openSystem(imgPath);
                    }
                }
            } catch (Exception e) {
                System.out.println(" !!! Ошибка ввода.");
            }
        }
    }
    private static int extractId(String name) {
        try {
            return Integer.parseInt(name.substring(name.indexOf("_") + 1, name.lastIndexOf(".")));
        } catch (Exception e) { return 0; }
    }
    private static void openSystem(String path) {
        try {
            Runtime.getRuntime().exec(new String[]{"cmd", "/c", "start", "\"\"", "\"" + path + "\""});
        } catch (IOException e) {
            log.error("Ошибка открытия: {}", path);
        }
    }
}