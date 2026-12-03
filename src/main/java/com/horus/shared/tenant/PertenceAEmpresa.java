package com.horus.shared.tenant;

import java.util.UUID;

/** Qualquer usuário logado que pertence a uma empresa. Mantém {@code shared} sem depender de {@code identity}. */
public interface PertenceAEmpresa {

    UUID empresaId();

    /** Id do próprio usuário. */
    UUID id();
}
