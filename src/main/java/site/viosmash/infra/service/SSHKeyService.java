package site.viosmash.infra.service;


import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.KeyPair;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.response.SSHKeyResponse;
import site.viosmash.infra.entity.SSHKey;
import site.viosmash.infra.repository.SSHKeyRepository;

import java.io.ByteArrayOutputStream;


import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;

@Slf4j
@Service
@RequiredArgsConstructor
public class SSHKeyService {

    private final SSHKeyRepository sshKeyRepository;

    @Transactional
    @LogActivity(action = Action.CREATE, module = Module.SSH_KEY, description = "Tạo khóa SSH #{#name}")
    public SSHKey create(String name) throws IllegalAccessException {
        try {
            JSch jsch = new JSch();

            // Generate RSA key pair
            KeyPair keyPair = KeyPair.genKeyPair(jsch, KeyPair.RSA, 2048);

            // Write private key to ByteArrayOutputStream
            ByteArrayOutputStream privateOut = new ByteArrayOutputStream();
            keyPair.writePrivateKey(privateOut);

            // Write public key to ByteArrayOutputStream
            ByteArrayOutputStream publicOut = new ByteArrayOutputStream();
            keyPair.writePublicKey(publicOut, "jsch-generated");

            // Convert to string
            String privateKey = privateOut.toString();
            String publicKey = publicOut.toString();

            SSHKey sshKey = new SSHKey()
                    .setPrivateKey(privateKey)
                    .setPublicKey(publicKey)
                    .setName(name);
            this.sshKeyRepository.save(sshKey);
            keyPair.dispose();

            return sshKey;
        } catch (JSchException e) {
            throw new IllegalAccessException("Generate key-pair error");
        }
    }

    public Page<SSHKeyResponse> getList(Pageable pageable, String keyword) {
        if(keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }
        String userId = null;

        return sshKeyRepository.findAllByKeyword(pageable, keyword, userId);
    }

    @LogActivity(action = Action.DELETE, module = Module.SSH_KEY, description = "Xóa khóa SSH #{#id}")
    public void deleteSSHKey(String id) {
        this.sshKeyRepository.deleteById(id);
    }

    public SSHKeyResponse findById(String sshKeyId) {
        return this.sshKeyRepository.findOneById(sshKeyId);
    }
}