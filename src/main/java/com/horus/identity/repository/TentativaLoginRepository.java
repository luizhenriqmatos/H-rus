package com.horus.identity.repository;

import com.horus.identity.domain.TentativaLogin;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TentativaLoginRepository extends JpaRepository<TentativaLogin, Long> {

    long countByEmailAndIpAndSucessoFalseAndEmAfter(String email, String ip, Instant desde);

    List<TentativaLogin> findByEmailOrderByEmDesc(String email);

    List<TentativaLogin> findTop20ByEmailOrderByEmDesc(String email);
}
