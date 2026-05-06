package site.viosmash.infra.util;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.repository.UserRepository;

@Component
@RequiredArgsConstructor
public class Util {

    private final UserRepository userRepository;
}
