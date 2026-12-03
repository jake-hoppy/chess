package server.websocket;

import org.eclipse.jetty.websocket.api.Session;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ConnectionManager {
    private final Map<Integer, Set<Session>> games = new ConcurrentHashMap<>();

    public void add(int gameID, Session session){
        games.computeIfAbsent(gameID, id -> ConcurrentHashMap.newKeySet()).add(session);
    }

    public void remove(int gameID, Session session){
        Set<Session> sessions = games.get(gameID);
        if (sessions != null){
            sessions.remove(session);
        }
    }

    public void removeEverywhere(Session session){
        for (Set<Session> sessions : games.values()){
            sessions.remove(session);
        }
    }
}
