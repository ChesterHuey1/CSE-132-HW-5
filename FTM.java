import java.sql.*;

public class FTM {
    public static void main(String[] args) throws Exception {
        Connection conn = null;
        Statement stmt = null;
        try {
            Class.forName("org.postgresql.Driver");
            conn = DriverManager.getConnection(
                "jdbc:postgresql://localhost:5432/ftm", "autograder", "");
            conn.setAutoCommit(true);
            stmt = conn.createStatement();

            stmt.execute("DROP TABLE IF EXISTS influence CASCADE");
            stmt.execute("DROP TABLE IF EXISTS ftm_delta CASCADE");
            stmt.execute("DROP TABLE IF EXISTS ftm_new_delta CASCADE");

            stmt.execute(
                "CREATE TABLE influence (" +
                "  who  TEXT REFERENCES customer(name)," +
                "  whom TEXT REFERENCES customer(name)" +
                ")");

            stmt.execute(
                "INSERT INTO influence " +
                "SELECT DISTINCT d1.cname, d2.cname " +
                "FROM transfer t " +
                "JOIN depositor d1 ON t.src = d1.ano " +
                "JOIN depositor d2 ON t.tgt = d2.ano");

            // Delta starts as the full base case
            stmt.execute("CREATE TABLE ftm_delta AS SELECT * FROM influence");

            while (true) {
                stmt.execute(
                    "CREATE TABLE ftm_new_delta AS " +
                    "SELECT d.who, i.whom " +
                    "FROM ftm_delta d JOIN influence i ON d.whom = i.who " +
                    "UNION " +
                    "SELECT i.who, d.whom " +
                    "FROM influence i JOIN ftm_delta d ON i.whom = d.who " +
                    "EXCEPT " +
                    "SELECT who, whom FROM influence");

                ResultSet rs = stmt.executeQuery(
                    "SELECT EXISTS (SELECT 1 FROM ftm_new_delta LIMIT 1)");
                rs.next();
                boolean hasNew = rs.getBoolean(1);
                rs.close();

                if (!hasNew) {
                    stmt.execute("DROP TABLE ftm_new_delta");
                    break;
                }

                stmt.execute("INSERT INTO influence SELECT * FROM ftm_new_delta");
                stmt.execute("DROP TABLE ftm_delta");
                stmt.execute("ALTER TABLE ftm_new_delta RENAME TO ftm_delta");
            }

            stmt.execute("DROP TABLE IF EXISTS ftm_delta");

        } finally {
            if (stmt != null) stmt.close();
            if (conn != null) conn.close();
        }
    }
}
