package site.viosmash.infra.service;

import com.jcraft.jsch.Channel;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.NodeRequest;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

@Slf4j
@Service
public class SshService {

    public String executeScript(NodeRequest nodeRequest,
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
            if(nodeRequest.getSshPrivateKey() != null && !nodeRequest.getSshPrivateKey().isEmpty()) {
                jsch.addIdentity(nodeRequest.getSshPrivateKey());
            }
            session = jsch.getSession(nodeRequest.getUsername(), nodeRequest.getIp(), nodeRequest.getSshPort());
            if(nodeRequest.getPassword() != null) {
                session.setPassword(nodeRequest.getPassword());
            }
            Properties config = new Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);

            session.connect();

            // ==== Copy script to remote ====
            scpToRemote(session, localScript, remoteScript);
            System.out.println("[+] Copied script to " + remoteScript);

            // ==== Build command ====
            String command = "chmod +x " + remoteScript + " && " + remoteScript
                    + (parameters != null && !parameters.isBlank() ? " " + parameters : "");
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

            log.info("[Success][SshService][executeScript](nodeHost: {})", nodeRequest.getIp());
            return output.toString();

        } catch (Exception e) {
            e.printStackTrace();
            log.error("[Error][SshService][executeScript](nodeHost: {})", nodeRequest.getIp());
            throw new RuntimeException(e);
        } finally {
            if (channel != null) channel.disconnect();
            if (session != null) session.disconnect();
        }
    }
    public String executeCommand(NodeRequest nodeRequest, String command) {
        JSch jsch = new JSch();
        Session session = null;
        ChannelExec channel = null;

        try {
            // Load the private key
            if(nodeRequest.getSshPrivateKey() != null && !nodeRequest.getSshPrivateKey().isEmpty()) {
                jsch.addIdentity(nodeRequest.getSshPrivateKey());
            }

            // Create SSH session
            session = jsch.getSession(nodeRequest.getUsername(), nodeRequest.getIp(), nodeRequest.getSshPort());
            if(nodeRequest.getPassword() != null) {
                session.setPassword(nodeRequest.getPassword());
            }
            // Avoid asking for key confirmation
            Properties config = new Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);

            session.connect();

            // Open exec channel
            channel = (ChannelExec) session.openChannel("exec");
            channel.setCommand(command);
            channel.setErrStream(System.err);

            InputStream inputStream = channel.getInputStream();
            channel.connect();

            // Read the output
            byte[] tmp = new byte[1024];
            StringBuilder output = new StringBuilder();
            while (true) {
                while (inputStream.available() > 0) {
                    int i = inputStream.read(tmp, 0, 1024);
                    if (i < 0) break;
                    output.append(new String(tmp, 0, i));
                }

                if (channel.isClosed()) {
                    break;
                }
                Thread.sleep(100);
            }
            log.info("[Success][SshService][executeCommand](nodeHost: {}, command: {})", nodeRequest.getIp(), command);
            return output.toString();

        } catch (Exception e) {
            e.printStackTrace();
            log.error("[Error][SshService][executeCommand](nodeHost: {}, command: {})", nodeRequest.getIp(), command);
            throw new RuntimeException(e);
        } finally {
            if (channel != null) channel.disconnect();
            if (session != null) session.disconnect();
        }
    }

    public int isServerAlive(NodeRequest nodeRequest, int timeoutMs) {
        JSch jsch = new JSch();
        Session session = null;
        try {
            // Load the private key
            if(nodeRequest.getSshPrivateKey() != null && !nodeRequest.getSshPrivateKey().isEmpty()) {
                jsch.addIdentity(nodeRequest.getSshPrivateKey());
            }

            // Create SSH session
            session = jsch.getSession(nodeRequest.getUsername(), nodeRequest.getIp(), nodeRequest.getSshPort());
            if(nodeRequest.getPassword() != null) {
                session.setPassword(nodeRequest.getPassword());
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