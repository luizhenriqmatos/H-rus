package com.horus.identity.repository;

import com.horus.identity.domain.Empresa;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmpresaRepository extends JpaRepository<Empresa, UUID> {}
