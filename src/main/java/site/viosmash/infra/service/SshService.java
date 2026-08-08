package site.viosmash.infra.service;

import com.jcraft.jsch.Channel;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import site.viosmash.infra.agent.Node;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

@Slf4j
@Service
public class SshService {

    public String executeScript(Node node,
                                InputStream localScriptStream,
                                String parameters,
                                String remoteFileName) throws IOException {
        JSch jsch = new JSch();
        Session session = null;
        ChannelExec channel = null;

        /**
         * local script
         */
        if (localScriptStream == null) {
            throw new RuntimeException("Script not found in resources");
        }

        Path tempFile = Files.createTempFile("setup-vm", ".sh");
        Files.copy(localScriptStream, tempFile, StandardCopyOption.REPLACE_EXISTING);
        localScriptStream.close();

        String localScript = tempFile.toAbsolutePath().toString();
        String remoteScript = "/tmp/" + remoteFileName;


        try {
            if (node.getSshPrivateKey() != null && !node.getSshPrivateKey().isEmpty()) {
                jsch.addIdentity(node.getSshPrivateKey());
            }
            session = jsch.getSession(node.getUsername(), node.getIp(), node.getSshPort());
            if (node.getPassword() != null) {
                session.setPassword(node.getPassword());
            }
            Properties config = new Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);

            session.connect();

            // ==== Copy script to remote ====
            scpToRemote(session, localScript, remoteScript);
            System.out.println("[+] Copied script to " + remoteScript);

            // ==== Build command ====
            String command =
                    "sed -i 's/\\r$//' " + remoteScript +
                            " && chmod +x " + remoteScript +
                            " && " + remoteScript +
                            (parameters != null && !parameters.isBlank() ? " " + parameters : "");

            System.out.println("[+] Running: " + command);

            channel = (ChannelExec) session.openChannel("exec");
            channel.setCommand(command);
            channel.setErrStream(System.err);

            InputStream inputStream = channel.getInputStream();
            channel.connect();

            byte[] tmp = new byte[1024];
            StringBuilder output = new StringBuilder();
            while (true) {
                while (inputStream.available() > 0) {
                    int i = inputStream.read(tmp, 0, 1024);
                    if (i < 0) break;
                    String res = new String(tmp, 0, i);
                    log.info("[cmd]: {}", res);
                    output.append(res);
                }

                if (channel.isClosed()) {
                    break;
                }
                Thread.sleep(100);
            }

            log.info("[Success][SshService][executeScript](nodeHost: {})", node.getIp());
            return output.toString();

        } catch (Exception e) {
            e.printStackTrace();
            log.error("[Error][SshService][executeScript](nodeHost: {})", node.getIp());
            throw new RuntimeException(e);
        } finally {
            if (channel != null) channel.disconnect();
            if (session != null) session.disconnect();
        }
    }

    public String executeCommand(Node node, String command) {
        return executeCommand(node, command, 3000, 60000);
    }

    public String executeCommand(Node node, String command, int executionTimeoutMs) {
        return executeCommand(node, command, 3000, executionTimeoutMs);
    }

    public String executeCommand(Node node, String command, int connectTimeoutMs, int executionTimeoutMs) {
        JSch jsch = new JSch();
        Session session = null;
        ChannelExec channel = null;

        try {
            // Load the private key
            if (node.getSshPrivateKey() != null && !node.getSshPrivateKey().isEmpty()) {
                jsch.addIdentity(node.getSshPrivateKey());
            }

            // Create SSH session
            session = jsch.getSession(node.getUsername(), node.getIp(), node.getSshPort());
            if (node.getPassword() != null) {
                session.setPassword(node.getPassword());
            }
            // Avoid asking for key confirmation
            Properties config = new Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);

            // Set socket read timeout so dead connections throw an exception
            session.setTimeout(executionTimeoutMs);
            session.connect(connectTimeoutMs);

            // Open exec channel
            channel = (ChannelExec) session.openChannel("exec");
            channel.setCommand(command);
            channel.setErrStream(System.err);

            InputStream inputStream = channel.getInputStream();
            channel.connect(connectTimeoutMs);

            // Read the output via non-blocking stream checks to allow execution timeout enforcement
            StringBuilder output = new StringBuilder();
            StringBuilder lineBuffer = new StringBuilder();
            byte[] tmp = new byte[1024];
            long startTime = System.currentTimeMillis();

            while (true) {

                while (inputStream.available() > 0) {
                    int i = inputStream.read(tmp, 0, 1024);
                    if (i < 0) break;
                    lineBuffer.append(new String(tmp, 0, i));

                    int newlineIdx;
                    while ((newlineIdx = lineBuffer.indexOf("\n")) != -1) {
                        String line = lineBuffer.substring(0, newlineIdx).replace("\r", "");
                        lineBuffer.delete(0, newlineIdx + 1);

                        output.append(line).append("\n");
                        processCommandProgressOrStatus(line);
                    }
                }

                if (channel.isClosed()) {
                    // Drain any remaining stream output after channel closes
                    while (inputStream.available() > 0) {
                        int i = inputStream.read(tmp, 0, 1024);
                        if (i < 0) break;
                        lineBuffer.append(new String(tmp, 0, i));
                    }
                    if (lineBuffer.length() > 0) {
                        String remaining = lineBuffer.toString().replace("\r", "");
                        for (String line : remaining.split("\n")) {
                            output.append(line).append("\n");
                            processCommandProgressOrStatus(line);
                        }
                    }
                    break;
                }

                if (System.currentTimeMillis() - startTime > executionTimeoutMs) {
                    log.error("[Timeout][SshService][executeCommand] Command exceeded execution timeout of {} ms (nodeHost: {}, command: {})", executionTimeoutMs, node.getIp(), command);
                    throw new RuntimeException("Command execution exceeded timeout of " + executionTimeoutMs + " ms");
                }

                Thread.sleep(100);
            }
            log.info("[Success][SshService][executeCommand](nodeHost: {}, command: {})", node.getIp(), command);
            return output.toString();

        } catch (Exception e) {
            e.printStackTrace();
            log.error("[Error][SshService][executeCommand](nodeHost: {}, command: {})", node.getIp(), command);
            throw new RuntimeException(e);
        } finally {
            if (channel != null) channel.disconnect();
            if (session != null) session.disconnect();
        }
    }

    private void processCommandProgressOrStatus(String line) {
        if (line.startsWith("PROGRESS:")) {
            String[] parts = line.split(":", 3);
            if (parts.length >= 3) {
                try {
                    int percent = Integer.parseInt(parts[1]);
                    String message = parts[2];
                    log.info("[VM_PROGRESS] {}% - {}", percent, message);
                    // ===== SEND TO FRONTEND =====
                    // websocketService.send(...)
                } catch (NumberFormatException e) {
                    log.warn("[VM_PROGRESS] Failed to parse percent from line: {}", line);
                }
            }
        } else if (line.startsWith("STATUS:FAILED:")) {
            String errorMessage = line.replace("STATUS:FAILED:", "");
            log.error("[VM_FAILED] {}", errorMessage);
            // websocketService.sendError(...)
        }
    }

    public int isServerAlive(Node node, int timeoutMs) {
        JSch jsch = new JSch();
        Session session = null;
        try {
            // Load the private key
            if (node.getSshPrivateKey() != null && !node.getSshPrivateKey().isEmpty()) {
                jsch.addIdentity(node.getSshPrivateKey());
            }

            // Create SSH session
            session = jsch.getSession(node.getUsername(), node.getIp(), node.getSshPort());
            if (node.getPassword() != null) {
                session.setPassword(node.getPassword());
            }
            // Avoid asking for key confirmation
            Properties config = new Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);

            session.connect(timeoutMs);

            return 1;
        } catch (Exception e) {
            return 0;
        } finally {
            if (session != null && session.isConnected()) {
                session.disconnect();
            }
        }
    }

    public void copyFile(Node node, InputStream localScriptStream, String remoteFile) throws IOException {
        JSch jsch = new JSch();
        Session session = null;
        ChannelExec channel = null;

        Path tempFile = Files.createTempFile("setup-vm", ".sh");
        Files.copy(localScriptStream, tempFile, StandardCopyOption.REPLACE_EXISTING);
        localScriptStream.close();

        String localScript = tempFile.toAbsolutePath().toString();
        String remoteScript = remoteFile;


        try {
            if (node.getSshPrivateKey() != null && !node.getSshPrivateKey().isEmpty()) {
                jsch.addIdentity(node.getSshPrivateKey());
            }
            session = jsch.getSession(node.getUsername(), node.getIp(), node.getSshPort());
            if (node.getPassword() != null) {
                session.setPassword(node.getPassword());
            }
            Properties config = new Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);

            session.connect();

            // ==== Copy script to remote ====
            scpToRemote(session, localScript, remoteScript);
            System.out.println("[+] Copied script to " + remoteScript);
        } catch (Exception e) {
            e.printStackTrace();
            log.error("[Error][SshService][executeScript](nodeHost: {})", node.getIp());
            throw new RuntimeException(e);
        } finally {
            if (channel != null) channel.disconnect();
            if (session != null) session.disconnect();
        }
    }

    private static void scpToRemote(Session session, String localFile, String remoteFile) throws Exception {
        boolean ptimestamp = true;
        FileInputStream fis = null;
        String command = "scp " + (ptimestamp ? "-p" : "") + " -t " + remoteFile;
        Channel channel = session.openChannel("exec");
        ((ChannelExec) channel).setCommand(command);

        OutputStream out = channel.getOutputStream();
        InputStream in = channel.getInputStream();

        channel.connect();

        if (checkAck(in) != 0) {
            throw new IOException("SCP failed at start");
        }

        File _lfile = new File(localFile);

        if (ptimestamp) {
            command = "T" + (_lfile.lastModified() / 1000) + " 0";
            command += (" " + (_lfile.lastModified() / 1000) + " 0\n");
            out.write(command.getBytes());
            out.flush();
            if (checkAck(in) != 0) {
                throw new IOException("SCP timestamp failed");
            }
        }

        long filesize = _lfile.length();
        command = "C0644 " + filesize + " ";
        if (localFile.lastIndexOf('/') > 0) {
            command += localFile.substring(localFile.lastIndexOf('/') + 1);
        } else {
            command += localFile;
        }
        command += "\n";
        out.write(command.getBytes());
        out.flush();
        if (checkAck(in) != 0) {
            throw new IOException("SCP file metadata failed");
        }

        fis = new FileInputStream(localFile);
        byte[] buf = new byte[1024];
        while (true) {
            int len = fis.read(buf, 0, buf.length);
            if (len <= 0) break;
            out.write(buf, 0, len);
        }
        fis.close();
        fis = null;
        out.write(0);
        out.flush();
        if (checkAck(in) != 0) {
            throw new IOException("SCP file data failed");
        }
        out.close();

        channel.disconnect();
    }

    private static int checkAck(InputStream in) throws IOException {
        int b = in.read();
        if (b == 0) return b;
        if (b == -1) return b;
        if (b == 1 || b == 2) {
            StringBuilder sb = new StringBuilder();
            int c;
            do {
                c = in.read();
                sb.append((char) c);
            } while (c != '\n');
            throw new IOException("SCP error: " + sb.toString());
        }
        return b;
    }
}