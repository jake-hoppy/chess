package server.websocket;

import org.eclipse.jetty.websocket.api.Session;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.google.gson.Gson;
import websocket.messages.ServerMessage;
import java.io.IOException;

public class ConnectionManager {
    private final Map<Integer, Set<Session>> games = new ConcurrentHashMap<>();
    private final Gson gson = new Gson();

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

    public void send(Session session, ServerMessage message){
        if(!session.isOpen()){
            return;
        }try{
            session.getRemote().sendString(gson.toJson(message));
        } catch (IOException e){
            System.out.println("Failed to send websocket message: " + e.getMessage());
        }
    }

    public void broadcast(int gameID, Session exclude, ServerMessage message){
        for (Session session : games.getOrDefault(gameID, Set.of())) {
            if(!session.equals(exclude)){
                send(session, message);
            }
        }
    }
}
