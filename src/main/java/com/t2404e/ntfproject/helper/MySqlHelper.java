package com.t2404e.ntfproject.helper;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
public class MySqlHelper {
    // Nên đổi tên DB tránh dấu '-' (vd: nft_project). Nếu vẫn dùng, URL vẫn ok.
    private static final String HOST = "127.0.0.1";
    private static final int    PORT = 3306;
    private static final String DB   = "nft" +
            ""; // hoặc "nft_project"
    private static final String USER = "root";
    private static final String PASS = "";

    // Thêm tham số để ổn định encoding & timezone & keepalive
    private static final String PARAMS =
            "useUnicode=true&characterEncoding=UTF-8&serverTimezone=UTC"
                    + "&tcpKeepAlive=true"                  // bật TCP keepalive
                    + "&allowPublicKeyRetrieval=true"       // nếu dùng caching_sha2_password
                    + "&useSSL=false";                      // tắt SSL local

    private static volatile Connection connection;

    // Khoá đồng bộ tránh race khi nhiều thread cùng mở lại kết nối
    private static final Object LOCK = new Object();

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            // Đăng ký hook đóng kết nối khi app tắt (cho đẹp)
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try { if (connection != null && !connection.isClosed()) connection.close(); } catch (Exception ignore) {}
            }));
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("MySQL Driver not found", e);
        }
    }

    private static String url() {
        return "jdbc:mysql://" + HOST + ":" + PORT + "/" + DB + "?" + PARAMS;
    }

    /**
     * Trả về 1 connection "dùng chung", tự kiểm tra và mở lại nếu đã bị đóng/timeout.
     * LƯU Ý: Khi dùng kiểu này, ở Repository KHÔNG được đóng connection.
     */
    public static Connection getConnection() {
        try {
            Connection conn = connection;
            if (conn == null || conn.isClosed() || !conn.isValid(2)) {
                synchronized (LOCK) {
                    conn = connection; // re-read
                    if (conn == null || conn.isClosed() || !conn.isValid(2)) {
                        // Close cũ nếu tồn tại (phòng case half-open)
                        try { if (conn != null) conn.close(); } catch (Exception ignore) {}
                        connection = DriverManager.getConnection(url(), USER, PASS);
                        System.out.println("[MySqlHelper] Opened new connection");
                    }
                }
            }
            return connection;
        } catch (SQLException e) {
            // Thử mở mới 1 lần nữa
            try {
                connection = DriverManager.getConnection(url(), USER, PASS);
                System.out.println("[MySqlHelper] Reconnected after failure");
                return connection;
            } catch (SQLException ex) {
                throw new RuntimeException("Cannot obtain MySQL connection", ex);
            }
        }
    }
}

