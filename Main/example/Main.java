package example;

import java.util.Scanner;

public class Main {

    // 定义为全局静态变量，方便在 AIChat 或其他地方引用
    public static UnityExpressionServer expressionServer;
    // 新增：全局静态情感处理器
    public static EmmaEmotionProcessor emmaProcessor;

    public static void main(String[] args) throws InterruptedException {
        // 1. 在端口 25533 启动 WebSocket 服务器
        expressionServer = new UnityExpressionServer(25533);
        expressionServer.start();

        // 2. 初始化 Emma 情感计算插件，并将 server 传入
        emmaProcessor = new EmmaEmotionProcessor(expressionServer);

        AIChat aiManager = new AIChat();
        Scanner scanner = new Scanner(System.in);

        // 等待 Unity 启动连接（视情况可缩短）
        Thread.sleep(2000);

        // 启动自动眨眼线程
        startAutoBlinkThread();

        System.out.println("===========================================");
        System.out.println("   爱音 (已启动 Unity 驱动与 Emma 情感支持)    ");
        System.out.println("   (输入文字开始对话，输入 'exit' 退出)   ");
        System.out.println("===========================================");

        while (true) {
            System.out.print("\n你: ");
            if (!scanner.hasNextLine()) break;

            String userInput = scanner.nextLine();

            if (userInput.equalsIgnoreCase("exit")) {
                System.out.println("系统关闭中");
                try {
                    expressionServer.stop(1000); // 关闭服务器
                } catch (Exception e) {
                    e.printStackTrace();
                }
                break;
            }

            // --- 示例：发送表情指令 ---
            // 说话时触发眨眼
            // --- 核心调用逻辑 ---
            // 在这里执行 AI 对话。
            // 提示：你需要在 AIChat 的 chatWithAI 方法内部，
            // 拿到 Python 返回的情感 JSON 后，调用 Main.emmaProcessor.processPythonJson(jsonStr);
            aiManager.chatWithAI(userInput);
            // 说话完恢复表情

            try { Thread.sleep(500); } catch (InterruptedException e) {}
        }
        scanner.close();
    }

    private static void startAutoBlinkThread() {
        new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(7000);
                    // 渐变实现眨眼效果
                    // 从0逐渐增加到1（闭眼过程）
                    for (float i = -0.1f; i <= 1.1f; i += 0.1f) {
                        expressionServer.sendExpression("Blink", i);
                        Thread.sleep(5); // 每次渐变间隔50毫秒
                    }
                    // 短暂保持闭眼状态
                    Thread.sleep(100);
                    // 从1逐渐减少到0（睁眼过程）
                    for (float i = 1.1f; i >= -0.1f; i -= 0.1f) {
                        expressionServer.sendExpression("Blink", i);
                        Thread.sleep(5); // 每次渐变间隔50毫秒
                    }
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        }).start();
    }
}
