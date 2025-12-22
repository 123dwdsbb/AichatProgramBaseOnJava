package example;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

public class UDPSender {
    private DatagramSocket socket;
    private InetAddress address;
    private int port;

    public UDPSender(String host, int port) {
        try {
            this.socket = new DatagramSocket();
            this.address = InetAddress.getByName(host);
            this.port = port;
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void sendMessage(String message) {
        try {
            byte[] buffer = message.getBytes();
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length, address, port);
            socket.send(packet);
        } catch (Exception e) {
            System.err.println("UDP 发送失败: " + e.getMessage());
        }
    }
}
