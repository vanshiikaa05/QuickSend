package gui;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import javax.swing.*;
import java.net.*;
import java.util.HashMap;
import java.util.Map;
public class HomeFrame extends JFrame {

    private File selectedFile;
    private ArrayList<String> transferHistory = new ArrayList<>();
    private JProgressBar progressBar;
    private DefaultListModel<String> deviceModel;
    private JList<String> deviceList;
    private Map<String, String> deviceIPs = new HashMap<>();
    public HomeFrame() {

        // Window settings
        setTitle("QuickSend - File Sharing");
        setSize(900, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        // Main panel
        JPanel mainPanel = new JPanel(new BorderLayout(15, 15));
        mainPanel.setBackground(new Color(245, 247, 250));
        mainPanel.setBorder(
            BorderFactory.createEmptyBorder(20, 20, 20, 20)
        );

        // Header
        JLabel title = new JLabel("QuickSend");
        title.setFont(new Font("Arial", Font.BOLD, 28));
        title.setForeground(new Color(40, 80, 160));

        JLabel subtitle = new JLabel(
            "Share files instantly over your local network"
        );
        subtitle.setFont(new Font("Arial", Font.PLAIN, 14));

        JPanel header = new JPanel(new GridLayout(2, 1));
        header.setBackground(new Color(245, 247, 250));
        header.add(title);
        header.add(subtitle);

        // Available devices section
        
        JLabel deviceTitle = new JLabel("Available Devices");
        deviceTitle.setFont(new Font("Arial", Font.BOLD, 18));

        deviceModel = new DefaultListModel<>();
        deviceList = new JList<>(deviceModel);
        deviceList.setFont(new Font("Arial", Font.PLAIN, 16));

        JScrollPane deviceScroll = new JScrollPane(deviceList);

        JButton scanButton = new JButton("Scan Devices");
        scanButton.addActionListener(e -> scanDevices());

        JPanel devicePanel = new JPanel(new BorderLayout(10, 10));
        devicePanel.setBackground(Color.WHITE);
        devicePanel.setBorder(
            BorderFactory.createEmptyBorder(15, 15, 15, 15)
        );

        devicePanel.add(deviceTitle, BorderLayout.NORTH);
        devicePanel.add(deviceScroll, BorderLayout.CENTER);
        devicePanel.add(scanButton, BorderLayout.SOUTH);

        // Buttons
        JButton selectButton = new JButton("Select File");
        JButton sendButton = new JButton("Send File");
        JButton historyButton = new JButton("Transfer History");
        historyButton.addActionListener(e -> {
            if (transferHistory.isEmpty()) {
                JOptionPane.showMessageDialog(
                        this,
                        "No transfer history yet.",
                        "Transfer History",
                        JOptionPane.INFORMATION_MESSAGE
                );
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        String.join("\n", transferHistory),
                        "Transfer History",
                        JOptionPane.INFORMATION_MESSAGE
                );
            }
        });
        progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setValue(0);

        JLabel fileInfo = new JLabel("No file selected");
        fileInfo.setFont(new Font("Arial", Font.PLAIN, 14));

        JPanel buttonPanel = new JPanel(
            new FlowLayout(FlowLayout.CENTER, 15, 10)
        );

        buttonPanel.setBackground(new Color(245, 247, 250));

        buttonPanel.add(selectButton);
        buttonPanel.add(fileInfo);
        buttonPanel.add(sendButton);
        buttonPanel.add(historyButton);
        buttonPanel.add(progressBar);
        // Footer
        JLabel footer = new JLabel(
            "QuickSend | LAN File Sharing Application"
        );

        footer.setHorizontalAlignment(JLabel.CENTER);
        footer.setFont(new Font("Arial", Font.PLAIN, 12));

        // File selection
        
        selectButton.addActionListener(e -> {

            JFileChooser fileChooser = new JFileChooser();

            int result = fileChooser.showOpenDialog(this);

            if (result == JFileChooser.APPROVE_OPTION) {

                selectedFile = fileChooser.getSelectedFile();

                String fileName = selectedFile.getName();

                long bytes = selectedFile.length();

        

                // Display file size
                double fileSize = bytes / (1024.0 * 1024.0);

                fileInfo.setText(
                    fileName + " | " +
                    String.format("%.2f MB", fileSize)
                );
            }
        });

        sendButton.addActionListener(e -> {
            if (selectedFile == null) {
                JOptionPane.showMessageDialog(this, "Please select a file first.");
                return;
            }

            String selectedDevice = deviceList.getSelectedValue();
            String host;

            if (selectedDevice != null && deviceIPs.containsKey(selectedDevice)) {
                host = deviceIPs.get(selectedDevice);
            } else {
                host = JOptionPane.showInputDialog(
                    this,
                    "Select a device or enter receiver IP:",
                    "127.0.0.1"
                );
            }

            if (host == null || host.trim().isEmpty()) {
                return;
            }

            File fileToSend = selectedFile;
            String receiverIP = host.trim();

            sendButton.setEnabled(false);
            progressBar.setValue(0);
            progressBar.setString("Sending...");

            SwingWorker<Void, Integer> worker = new SwingWorker<Void, Integer>() {

                @Override
                protected Void doInBackground() throws Exception {
                    FileSender.sendFile(fileToSend, receiverIP, percent -> {
                        publish(percent);
                    });
                    return null;
                }

                @Override
                protected void process(java.util.List<Integer> updates) {
                    int latestPercent = updates.get(updates.size() - 1);
                    progressBar.setValue(latestPercent);
                    progressBar.setString(latestPercent + "%");
                }

                @Override
                protected void done() {
                    sendButton.setEnabled(true);

                    try {
                        get();

                        transferHistory.add(
                            fileToSend.getName() + " → " + receiverIP
                        );

                        progressBar.setValue(100);
                        progressBar.setString("Completed");

                        JOptionPane.showMessageDialog(
                            HomeFrame.this,
                            "File sent successfully!"
                        );

                    } catch (Exception ex) {
                        progressBar.setString("Failed");

                        JOptionPane.showMessageDialog(
                            HomeFrame.this,
                            "Could not send file: " + ex.getMessage(),
                            "Send Error",
                            JOptionPane.ERROR_MESSAGE
                        );
                    }
                }
            };

            worker.execute();
        });      
        // Add components
        mainPanel.add(header, BorderLayout.NORTH);
        mainPanel.add(devicePanel, BorderLayout.CENTER);
        mainPanel.add(buttonPanel, BorderLayout.SOUTH);

        add(mainPanel, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
        FileReceiver.start();
    }
    
    private void scanDevices() {
        deviceModel.clear();
        deviceIPs.clear();

        SwingWorker<Void, String[]> worker =
            new SwingWorker<Void, String[]>() {

            @Override
            protected Void doInBackground() {
                try (DatagramSocket socket = new DatagramSocket()) {
                    socket.setBroadcast(true);
                    socket.setSoTimeout(1500);

                    byte[] data = "QUICKSEND_DISCOVER".getBytes();

                    DatagramPacket request = new DatagramPacket(
                        data, data.length,
                        InetAddress.getByName("255.255.255.255"), 5001
                    );

                    socket.send(request);

                    long endTime = System.currentTimeMillis() + 1500;

                    while (System.currentTimeMillis() < endTime) {
                        try {
                            byte[] buffer = new byte[1024];
                            DatagramPacket response =
                                new DatagramPacket(buffer, buffer.length);

                            socket.receive(response);

                            String message = new String(
                                response.getData(),
                                response.getOffset(),
                                response.getLength()
                            );

                            if (message.startsWith("QUICKSEND|")) {
                                String name =
                                    message.substring("QUICKSEND|".length());
                                String ip =
                                    response.getAddress().getHostAddress();

                                publish(new String[] { name, ip });
                            }
                        } catch (SocketTimeoutException ex) {
                            break;
                        }
                    }
                } catch (IOException ex) {
                    System.err.println("Device scan error: " + ex.getMessage());
                }

                return null;
            }

            @Override
            protected void process(java.util.List<String[]> devices) {
                for (String[] device : devices) {
                    String display = device[0] + " (" + device[1] + ")";

                    if (!deviceIPs.containsKey(display)) {
                        deviceIPs.put(display, device[1]);
                        deviceModel.addElement(display);
                    }
                }
            }

            @Override
            protected void done() {
                if (deviceModel.isEmpty()) {
                    deviceModel.addElement("No devices found");
                }
            }
        };

        worker.execute();
    }
}
