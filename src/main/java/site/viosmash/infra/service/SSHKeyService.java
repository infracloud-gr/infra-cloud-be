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
import site.viosmash.infra.entity.User;
import site.viosmash.infra.repository.SSHKeyRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.RoleType;

import java.io.ByteArrayOutputStream;


@Slf4j
@Service
@RequiredArgsConstructor
public class SSHKeyService {

    private final SSHKeyRepository sshKeyRepository;

    private final Util util;

    @Transactional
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

        User user = util.getUser();
        if (user.getRoleType().equals(RoleType.USER.getValue())) {
            userId = user.getId();
        }

        return sshKeyRepository.findAllByKeyword(pageable, keyword, userId);
    }

    public void deleteSSHKey(String id) {
        this.sshKeyRepository.deleteById(id);
    }

    public SSHKeyResponse findById(String sshKeyId) {
        return this.sshKeyRepository.findOneById(sshKeyId);
    }
}