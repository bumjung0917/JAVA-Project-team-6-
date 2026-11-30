package javaproject_06;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * MySQL 연결을 만들어 주는 클래스.
 * 비밀번호는 코드에 쓰지 않고 환경변수 DB_PASSWORD 에서 읽는다.
 *
 * 사용법:
 *   try (Connection conn = DBConnection.getConnection()) { ... }
 */
public class DBConnection {

    // 접속 주소 (DB 이름이 team_project 가 아니면 아래 주소의 이름만 바꾸세요)
    private static final String URL =
            "jdbc:mysql://localhost:3306/team_project"
          + "?serverTimezone=Asia/Seoul&characterEncoding=UTF-8"
          + "&useSSL=false&allowPublicKeyRetrieval=true"
          + "&connectTimeout=3000&socketTimeout=15000";   // DB가 꺼져 있어도 3초 안에 포기

    private static final String USER = "root";

    public static Connection getConnection() throws SQLException {
        String password = System.getenv("DB_PASSWORD");
        if (password == null) {
            throw new IllegalStateException(
                "환경변수 DB_PASSWORD가 설정되지 않았습니다. (Run Configurations → Environment에서 추가)");
        }
        return DriverManager.getConnection(URL, USER, password);
    }
}