package javaproject_06;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public class ChatFileManager {

    // 채팅 기록 저장 폴더
    private static final String CHAT_FOLDER = "chat";

    // 업무 카드별 채팅 저장
    public static void saveChat(int taskId, String message) {

        try {
            Path folder = Paths.get(CHAT_FOLDER);
            Files.createDirectories(folder);

            Path file = folder.resolve("task_" + taskId + ".txt");

            // 한글 및 줄바꿈이 포함된 메시지도 안전하게 저장
            String encoded = Base64.getEncoder().encodeToString(
                message.getBytes(StandardCharsets.UTF_8)
            );

            Files.write(
                file,
                (encoded + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
            );

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // 업무 카드별 채팅 기록 불러오기
    public static List<String> loadChat(int taskId) {

        List<String> messages = new ArrayList<>();

        Path file = Paths.get(
            CHAT_FOLDER,
            "task_" + taskId + ".txt"
        );

        if (!Files.exists(file)) {
            return messages;
        }

        try {
            List<String> lines = Files.readAllLines(
                file,
                StandardCharsets.UTF_8
            );

            for (String line : lines) {
                if (!line.trim().isEmpty()) {
                    String decoded = new String(
                        Base64.getDecoder().decode(line),
                        StandardCharsets.UTF_8
                    );

                    messages.add(decoded);
                }
            }

        } catch (IOException | IllegalArgumentException e) {
            e.printStackTrace();
        }

        return messages;
    }
}
