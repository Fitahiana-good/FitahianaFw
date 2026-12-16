package sante.security;

import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import sante.model.Utilisateur;
import sante.service.*;

/** Sessions opaques du portail : jamais le mot de passe dans PHP ou les URL. */
public class PortalSessions {
  private record Session(long accountId,String email,Instant expires) {}
  public record Login(String token,String expiresAt) {}
  private final Map<String,Session> sessions=new ConcurrentHashMap<>();
  private final SecureRandom random=new SecureRandom();
  private final AuthService auth;
  private final UtilisateurService users;
  private final Clock clock;
  public PortalSessions(AuthService auth,UtilisateurService users) { this(auth,users,Clock.systemUTC()); }
  public PortalSessions(AuthService auth,UtilisateurService users,Clock clock) {
    this.auth=auth; this.users=users; this.clock=clock;
  }
  public synchronized Login login(String email,String password) {
    if(!auth.auth(email,password)) return null;
    Instant now=clock.instant();
    sessions.entrySet().removeIf(e->!e.getValue().expires().isAfter(now));
    if(sessions.size()>=10000) throw new IllegalStateException("Trop de sessions actives.");
    byte[] bytes=new byte[32]; random.nextBytes(bytes);
    String token=HexFormat.of().formatHex(bytes);
    var user=users.findByEmail(email);
    if(user==null) return null;
    Instant expires=now.plus(Duration.ofMinutes(30));
    sessions.put(token,new Session(user.getId(),user.getEmail(),expires));
    return new Login(token,expires.toString());
  }
  public Utilisateur resolve(String token) {
    if(token==null) return null;
    Session s=sessions.get(token);
    if(s==null) return null;
    if(!s.expires().isAfter(clock.instant())) { sessions.remove(token); return null; }
    var user=users.findByEmail(s.email());
    if(user==null || user.getId()!=s.accountId()) { sessions.remove(token); return null; }
    return user;
  }
  public void logout(String token) { if(token!=null) sessions.remove(token); }
  public void clear() { sessions.clear(); }
}
