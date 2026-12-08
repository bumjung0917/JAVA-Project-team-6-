package javaproject_06;

import java.io.*;
import java.time.*;
import java.util.*;

class CalendarFileManager {

    private static final String FILE_NAME = "calendar_events.dat";

    // 일정 저장
    static void save() {
        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(new FileOutputStream(FILE_NAME)))) {

            out.writeInt(Store.events.size());

            for (Store.Event e : Store.events) {
                out.writeUTF(e.title);
                out.writeUTF(e.date.toString());
                out.writeUTF(e.start.toString());
                out.writeUTF(e.end.toString());

                out.writeInt(e.people.size());
                for (String person : e.people) {
                    out.writeUTF(person);
                }

                out.writeInt(e.alerts.size());
                for (Integer alert : e.alerts) {
                    out.writeInt(alert);
                }
            }

        } catch (IOException e) {
            Store.msg("캘린더 일정 저장 실패\n" + e.getMessage());
        }
    }

    // 일정 불러오기
    static void load() {
        File file = new File(FILE_NAME);

        if (!file.exists()) return;

        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(new FileInputStream(file)))) {

            List<Store.Event> loaded = new ArrayList<>();

            int count = in.readInt();

            if (count < 0 || count > 10000) {
                throw new IOException("일정 파일의 데이터가 올바르지 않습니다.");
            }

            for (int i = 0; i < count; i++) {
                String title = in.readUTF();
                LocalDate date = LocalDate.parse(in.readUTF());
                LocalTime start = LocalTime.parse(in.readUTF());
                LocalTime end = LocalTime.parse(in.readUTF());

                int peopleCount = in.readInt();
                if (peopleCount < 0 || peopleCount > 1000) {
                    throw new IOException("참여자 데이터가 올바르지 않습니다.");
                }

                List<String> people = new ArrayList<>();

                for (int j = 0; j < peopleCount; j++) {
                    people.add(in.readUTF());
                }

                Store.Event event = new Store.Event(
                    title, date, start, end, people
                );

                int alertCount = in.readInt();
                if (alertCount < 0 || alertCount > 100) {
                    throw new IOException("알림 데이터가 올바르지 않습니다.");
                }

                for (int j = 0; j < alertCount; j++) {
                    event.alerts.add(in.readInt());
                }

                loaded.add(event);
            }

            Store.events.clear();
            Store.events.addAll(loaded);

        } catch (Exception e) {
            Store.msg("저장된 일정을 불러오지 못했습니다.\n" + e.getMessage());
        }
    }
}
