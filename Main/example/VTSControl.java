package example;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import java.net.URI;

public class VTSControl extends WebSocketClient {

    private String authenticationToken = ""; // 用于存储 VTS 返回的授权码
    private boolean isAuthenticated = false;

    public VTSControl(URI serverUri) {
        super(serverUri);
    }

    @Override
    public void onOpen(ServerHandshake handshakedata) {
        System.out.println("已连接到 VTube Studio，正在申请 Token...");
        // 第一步：申请 Token (第一次运行请在 VTS 软件里点“允许”)
        String requestTokenJson = "{"
                + "\"apiName\": \"VTubeStudioPublicAPI\","
                + "\"apiVersion\": \"1.0\","
                + "\"requestID\": \"TokenRequest\","
                + "\"messageType\": \"AuthenticationTokenRequest\","
                + "\"data\": {"
                + "    \"pluginName\": \"JavaBlinkControl\","
                + "    \"pluginDeveloper\": \"DeepSeekPartner\""
                + "}"
                + "}";
        send(requestTokenJson);
    }

    @Override
    public void onMessage(String message) {
        // 第二步：接收 Token 并进行登录认证
        if (message.contains("AuthenticationTokenResponse")) {
            this.authenticationToken = extractValue(message, "authenticationToken");
            System.out.println("成功获取 Token: " + authenticationToken);

            // 立即使用 Token 进行认证登录
            String authJson = "{"
                    + "\"apiName\": \"VTubeStudioPublicAPI\","
                    + "\"apiVersion\": \"1.0\","
                    + "\"requestID\": \"LoginRequest\","
                    + "\"messageType\": \"AuthenticationRequest\","
                    + "\"data\": {"
                    + "    \"pluginName\": \"JavaBlinkControl\","
                    + "    \"pluginDeveloper\": \"DeepSeekPartner\","
                    + "    \"authenticationToken\": \"" + authenticationToken + "\""
                    + "}"
                    + "}";
            send(authJson);
        }

        // 第三步：认证通过后，开启眨眼循环
        if (message.contains("AuthenticationResponse") && message.contains("\"authenticated\":true")) {
            System.out.println("身份验证成功！模型现在听你指挥了。");
            this.isAuthenticated = true;
            startBlinkLoop();
        }
    }

    // 循环眨眼逻辑
    private void startBlinkLoop() {
        new Thread(() -> {
            try {
                while (isAuthenticated) {
                    System.out.println("执行动作：眨眼");
                    injectParam("EyeOpenLeft", 0.0);
                    injectParam("EyeOpenRight", 0.0);
                    Thread.sleep(200);
                    injectParam("EyeOpenLeft", 1.0);
                    injectParam("EyeOpenRight", 1.0);
                    Thread.sleep(200);

                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    // 封装参数注入指令
    private void injectParam(String paramName, double value) {
        String json = "{"
                + "\"apiName\": \"VTubeStudioPublicAPI\","
                + "\"apiVersion\": \"1.0\","
                + "\"requestID\": \"InjectData\","
                + "\"messageType\": \"InjectParameterDataRequest\","
                + "\"data\": {"
                + "    \"parameterValues\": ["
                + "        { \"id\": \"" + paramName + "\", \"value\": " + value + " }"
                + "    ]"
                + "}"
                + "}";
        send(json);
    }

    // 简单的字符串提取工具（为了不依赖额外的 JSON 库）
    private String extractValue(String json, String key) {
        String search = "\"" + key + "\":\"";
        int start = json.indexOf(search) + search.length();
        int end = json.indexOf("\"", start);
        return json.substring(start, end);
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        System.out.println("连接已关闭: " + reason);
    }

    @Override
    public void onError(Exception ex) {
        System.err.println("发生错误: " + ex.getMessage());
    }

    public static void main(String[] args) throws Exception {
        // 请确保 VTS 设置里的端口确实是 8001
        VTSControl client = new VTSControl(new URI("ws://127.0.0.1:8001"));
        client.connect();
    }
}
