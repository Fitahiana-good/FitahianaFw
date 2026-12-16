package sante.repository;

import java.sql.*;
import java.util.*;

final class Jdbc {
  interface Row<T> { T read(ResultSet result) throws SQLException; }
  static <T> List<T> list(Database db, String sql, Row<T> row, Object... args) {
    try (var c = db.open(); var s = prepare(c, sql, args); var r = s.executeQuery()) {
      List<T> result = new ArrayList<>();
      while (r.next()) result.add(row.read(r));
      return result;
    } catch (SQLException e) { throw failure(e); }
  }
  static PreparedStatement prepare(Connection c, String sql, Object... args) throws SQLException {
    var s = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
    try {
      for (int i=0; i<args.length; i++) s.setObject(i+1,args[i]);
      return s;
    } catch (SQLException e) { s.close(); throw e; }
  }
  static long insert(Connection c, String sql, Object... args) throws SQLException {
    try (var s = prepare(c,sql,args)) {
      s.executeUpdate();
      try (var r = s.getGeneratedKeys()) {
        if (!r.next()) throw new SQLException("Identifiant non retourné");
        return r.getLong(1);
      }
    }
  }
  static long insert(Database db, String sql, Object... args) {
    try (var c=db.open()) { return insert(c,sql,args); }
    catch (SQLException e) { throw failure(e); }
  }
  static boolean execute(Database db, String sql, Object... args) {
    try (var c=db.open(); var s=prepare(c,sql,args)) { return s.executeUpdate()>0; }
    catch (SQLException e) { throw failure(e); }
  }
  static <T> T first(List<T> rows) { return rows.isEmpty()?null:rows.get(0); }
  static RuntimeException failure(SQLException e) {
    if ("23505".equals(e.getSQLState())) return new IllegalArgumentException("Cette valeur existe déjà.");
    if ("23503".equals(e.getSQLState()) || "23506".equals(e.getSQLState()))
      return new IllegalArgumentException("Référence absente ou élément déjà utilisé dans une consultation.");
    return new IllegalStateException("Erreur de base de données",e);
  }
}
