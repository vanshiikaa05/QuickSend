package gui;

import java.io.*;
import java.net.*;
import java.util.function.IntConsumer;

public class FileSender {

    public static void sendFile(
            File file, String host, IntConsumer progress
    ) throws IOException {

        try (
            Socket socket = new Socket(host, 5000);
            DataOutputStream output =
                new DataOutputStream(socket.getOutputStream());
            DataInputStream input =
                new DataInputStream(socket.getInputStream());
            FileInputStream fileInput = new FileInputStream(file)
        ) {
            // Send file details first
            output.writeUTF(file.getName());
            output.writeLong(file.length());
            output.flush();

            // Wait for receiver's decision
            String response = input.readUTF();

            if (!response.equals("ACCEPT")) {
                throw new IOException("Receiver rejected the file.");
            }

            // Send file only after acceptance
            byte[] buffer = new byte[4096];
            long totalSent = 0;
            long fileSize = file.length();
            int bytesRead;

            while ((bytesRead = fileInput.read(buffer)) != -1) {
                output.write(buffer, 0, bytesRead);
                totalSent += bytesRead;

                int percent = (int) ((totalSent * 100) / fileSize);
                progress.accept(percent);
            }

            output.flush();
        }
    }
}