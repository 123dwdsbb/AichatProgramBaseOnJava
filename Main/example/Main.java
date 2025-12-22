package example;

import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        AIChat aiManager = new AIChat();
        Scanner scanner = new Scanner(System.in);

        System.out.println("===========================================");
        System.out.println("   爱音    ");
        System.out.println("   (输入文字开始对话，输入 'exit' 退出)   ");
        System.out.println("===========================================");
        System.out.print("\n你: ");
        while (true) {

            if (!scanner.hasNextLine()) break;

            String userInput = scanner.nextLine();

            if (userInput.equalsIgnoreCase("exit")) {
                System.out.println("系统关闭中");
                break;
            }
            aiManager.chatWithAI(userInput);
            try { Thread.sleep(500); } catch (InterruptedException e) {}
        }
        scanner.close();
    }
}
