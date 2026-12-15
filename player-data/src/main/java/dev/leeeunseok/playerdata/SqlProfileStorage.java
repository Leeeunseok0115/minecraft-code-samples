package dev.leeeunseok.playerdata;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** SQLite / MySQL 저장소. 저장 스레드가 하나라 커넥션도 하나만 쓴다. */
public final class SqlProfileStorage implements ProfileStorage {
    private enum Dialect { SQLITE, MYSQL }

    private static final Pattern PREFIX = Pattern.compile("[A-Za-z0-9_]{0,32}");

    private final Dialect dialect;
    private final String url;
    private final String user;
    private final String password;
    private final String profiles;
    private final String stats;
    private Connection connection;

    private SqlProfileStorage(Dialect dialect, String url, String user, String password, String tablePrefix) {
        // 테이블 이름은 ? 로 바인딩할 수 없어서 글자를 제한한다
        if (!PREFIX.matcher(tablePrefix).matches()) {
            throw new IllegalArgumentException("table-prefix 는 영문, 숫자, _ 만 쓸 수 있습니다: " + tablePrefix);
        }
        this.dialect = dialect;
        this.url = url;
        this.user = user;
        this.password = password;
        this.profiles = tablePrefix + "profiles";
        this.stats = tablePrefix + "stats";
    }

    public static SqlProfileStorage sqlite(Path file, String tablePrefix) {
        return new SqlProfileStorage(Dialect.SQLITE, "jdbc:sqlite:" + file.toAbsolutePath(), null, null, tablePrefix);
    }

    public static SqlProfileStorage mysql(String host, int port, String database, String user, String password,
                                          boolean useSsl, String tablePrefix) {
        String url = "jdbc:mysql://" + host + ":" + port + "/" + database + "?useSSL=" + useSsl + "&characterEncoding=utf8";
        return new SqlProfileStorage(Dialect.MYSQL, url, user, password, tablePrefix);
    }

    @Override
    public void init() throws SQLException {
        try (Statement st = connection().createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + profiles + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                    + "level INT NOT NULL, exp BIGINT NOT NULL, points INT NOT NULL)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + stats + " (uuid VARCHAR(36) NOT NULL, "
                    + "stat VARCHAR(64) NOT NULL, points INT NOT NULL, PRIMARY KEY (uuid, stat))");
        }
    }

    @Override
    public Optional<ProfileSnapshot> load(UUID uuid) throws SQLException {
        Connection c = connection();
        Map<String, Integer> allocated = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT stat, points FROM " + stats + " WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) allocated.put(rs.getString(1), rs.getInt(2));
            }
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT level, exp, points FROM " + profiles + " WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new ProfileSnapshot(uuid, rs.getInt(1), rs.getLong(2), rs.getInt(3), allocated));
            }
        }
    }

    @Override
    public void save(ProfileSnapshot s) throws SQLException {
        Connection c = connection();
        c.setAutoCommit(false);
        try {
            writeProfile(c, s);
            writeStats(c, s);
            c.commit();
        } catch (SQLException e) {
            try {
                c.rollback();
            } catch (SQLException rollbackError) {
                e.addSuppressed(rollbackError);
            }
            throw e;
        } finally {
            try {
                c.setAutoCommit(true);
            } catch (SQLException ignored) {
                // 끊긴 커넥션은 다음 connection() 에서 다시 연다
            }
        }
    }

    private void writeProfile(Connection c, ProfileSnapshot s) throws SQLException {
        String insert = "INSERT INTO " + profiles + " (uuid, level, exp, points) VALUES (?, ?, ?, ?) ";
        String upsert = insert + switch (dialect) {
            case SQLITE -> "ON CONFLICT(uuid) DO UPDATE SET level = excluded.level, exp = excluded.exp, points = excluded.points";
            case MYSQL -> "ON DUPLICATE KEY UPDATE level = VALUES(level), exp = VALUES(exp), points = VALUES(points)";
        };
        try (PreparedStatement ps = c.prepareStatement(upsert)) {
            ps.setString(1, s.uuid().toString());
            ps.setInt(2, s.level());
            ps.setLong(3, s.exp());
            ps.setInt(4, s.unspentPoints());
            ps.executeUpdate();
        }
    }

    private void writeStats(Connection c, ProfileSnapshot s) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + stats + " WHERE uuid = ?")) {
            ps.setString(1, s.uuid().toString());
            ps.executeUpdate();
        }
        if (s.stats().isEmpty()) return;
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO " + stats + " (uuid, stat, points) VALUES (?, ?, ?)")) {
            for (Map.Entry<String, Integer> e : s.stats().entrySet()) {
                ps.setString(1, s.uuid().toString());
                ps.setString(2, e.getKey());
                ps.setInt(3, e.getValue());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private Connection connection() throws SQLException {
        if (connection != null && connection.isValid(2)) return connection;
        close();
        connection = user == null ? DriverManager.getConnection(url) : DriverManager.getConnection(url, user, password);
        return connection;
    }

    @Override
    public void close() {
        if (connection == null) return;
        try {
            connection.close();
        } catch (SQLException ignored) {
            // 이미 끊긴 커넥션
        }
        connection = null;
    }
}
