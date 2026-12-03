package com.horus.shared.tenant;

import java.util.Map;
import java.util.UUID;
import org.hibernate.cfg.MultiTenancySettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;

/**
 * Liga o {@link TenantContext} ao Hibernate. Entidades com {@code @TenantId} ganham um filtro automático
 * {@code empresa_id = :empresa} em toda consulta e recebem a empresa atual ao serem gravadas.
 */
@Component
class ResolvedorDeEmpresa implements CurrentTenantIdentifierResolver<UUID>, HibernatePropertiesCustomizer {

    @Override
    public UUID resolveCurrentTenantIdentifier() {
        return TenantContext.atual();
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }

    @Override
    public boolean isRoot(UUID empresaId) {
        return TenantContext.SISTEMA.equals(empresaId);
    }

    @Override
    public void customize(Map<String, Object> propriedades) {
        propriedades.put(MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
