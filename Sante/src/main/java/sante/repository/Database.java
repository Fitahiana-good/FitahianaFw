package sante.repository;

import java.nio.charset.StandardCharsets;
import java.sql.*;

public class Database {
  private final String url, user, password;

  public Database(String url, String user, String password) {
    this.url = url;
    this.user = user;
    this.password = password;
  }

  public Connection open() throws SQLException {
    return DriverManager.getConnection(url, user, password);
  }

  public void initialize() {
    try {
      Class.forName("org.h2.Driver");
      try (var in = Database.class.getResourceAsStream("/schema.sql");
          var c = open();
          var s = c.createStatement()) {
        for (String sql : new String(in.readAllBytes(), StandardCharsets.UTF_8).split(";"))
          if (!sql.isBlank()) s.execute(sql);
      }
    } catch (Exception e) {
      throw new IllegalStateException("Initialisation de la base impossible", e);
    }
  }
}
