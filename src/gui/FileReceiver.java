package gui;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import javax.swing.*;

public class FileReceiver {

    private static final int TCP_PORT = 5000;
    private static final int DISCOVERY_PORT = 5001;

    private static boolean started = false;

    // HomeFrame se call hoga
    public static synchronized void start() {
        if (started) {
            return;
        }

        started = true;
        startDiscovery();

        Thread serverThread = new Thread(FileReceiver::startServer);
        serverThread.setDaemon(true);
        serverThread.start();
    }

    private static void startServer() {
        try (ServerSocket server = new ServerSocket(TCP_PORT)) {

            while (true) {
                Socket socket = server.accept();

                Thread transferThread =
                        new Thread(() -> receiveFile(socket));

                transferThread.setDaemon(true);
                transferThread.start();
            }

        } catch (IOException e) {
            showMessage(
                    "Receiver start nahi ho paya.\nPort " + TCP_PORT
                            + " already in use ho sakta hai.\n"
                            + e.getMessage(),
                    "Receiver Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private static void startDiscovery() {
        Thread discoveryThread = new Thread(() -> {
            try (DatagramSocket socket =
                         new DatagramSocket(DISCOVERY_PORT)) {

                byte[] buffer = new byte[1024];

                while (true) {
                    DatagramPacket request =
                            new DatagramPacket(buffer, buffer.length);

                    socket.receive(request);

                    String message = new String(
                            request.getData(),
                            request.getOffset(),
                            request.getLength()
                    );

                    if (message.equals("QUICKSEND_DISCOVER")) {
                        String deviceName =
                                InetAddress.getLocalHost().getHostName();

                        byte[] response =
                                ("QUICKSEND|" + deviceName).getBytes();

                        DatagramPacket reply = new DatagramPacket(
                                response,
                                response.length,
                                request.getAddress(),
                                request.getPort()
                        );

                        socket.send(reply);
                    }
                }

            } catch (IOException e) {
                System.out.println("Discovery error: " + e.getMessage());
            }
        });

        discoveryThread.setDaemon(true);
        discoveryThread.start();
    }

    private static void receiveFile(Socket socket) {
        try (
            Socket connection = socket;
            DataInputStream input =
                    new DataInputStream(connection.getInputStream());
            DataOutputStream output =
                    new DataOutputStream(connection.getOutputStream())
        ) {
            String fileName = input.readUTF();
            long fileSize = input.readLong();

            // App mein Accept / Decline popup
            final int[] choice = new int[1];

            SwingUtilities.invokeAndWait(() -> {
                String message = "File: " + fileName
                        + "\nSize: " + fileSize + " bytes"
                        + "\n\nDo you want to accept this file?";

                choice[0] = JOptionPane.showConfirmDialog(
                        null,
                        message,
                        "Incoming File",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE
                );
            });

            boolean accepted = choice[0] == JOptionPane.YES_OPTION;

            if (!accepted) {
                output.writeUTF("REJECT");
                output.flush();
                return;
            }

            output.writeUTF("ACCEPT");
            output.flush();

            Path folder = Paths.get("ReceivedFiles");
            Files.createDirectories(folder);

            String safeFileName =
                    Paths.get(fileName).getFileName().toString();

            Path outputFile = folder.resolve(safeFileName);

            try (OutputStream fileOutput =
                         Files.newOutputStream(outputFile)) {

                byte[] buffer = new byte[4096];
                long remaining = fileSize;

                while (remaining > 0) {
                    int bytesRead = input.read(
                            buffer,
                            0,
                            (int) Math.min(buffer.length, remaining)
                    );

                    if (bytesRead == -1) {
                        throw new EOFException("Transfer interrupted");
                    }

                    fileOutput.write(buffer, 0, bytesRead);
                    remaining -= bytesRead;
                }
            }

            showMessage(
                    "File received successfully!\n\nSaved at:\n"
                            + outputFile.toAbsolutePath(),
                    "Transfer Complete",
                    JOptionPane.INFORMATION_MESSAGE
            );

        } catch (Exception e) {
            showMessage(
                    "File receive error:\n" + e.getMessage(),
                    "Transfer Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private static void showMessage(
            String message, String title, int messageType) {

        SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(
                        null, message, title, messageType
                )
        );
    }
}