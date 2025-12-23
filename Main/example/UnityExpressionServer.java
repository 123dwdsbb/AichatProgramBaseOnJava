package example;

import org.java_websocket.server.WebSocketServer;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import java.net.InetSocketAddress;

public class UnityExpressionServer extends WebSocketServer {
    private WebSocket unityClient = null;

    public UnityExpressionServer(int port) {
        super(new InetSocketAddress(port));
    }
    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        this.unityClient = conn;
        System.out.println("Unity 已连接");
    }
    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        this.unityClient = null;
        System.out.println("Unity 已断开");
    }

    public void sendExpression(String expr, float weight) {
        if (unityClient != null && unityClient.isOpen()) {
            // 构造简单的 JSON 供 Unity 的 LateUpdate 强刷
            String json = "{\"expr\":\"" + expr + "\",\"weight\":" + weight + "}";
            unityClient.send(json);
        }
    }
    @Override public void onMessage(WebSocket conn, String message) {}
    @Override public void onError(WebSocket conn, Exception ex) { ex.printStackTrace(); }
    @Override public void onStart() { System.out.println("WebSocket 服务启动成功"); }
}
