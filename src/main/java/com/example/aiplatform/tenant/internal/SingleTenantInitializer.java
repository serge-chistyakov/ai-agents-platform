package com.example.aiplatform.tenant.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Создаёт дефолтный тенант при старте приложения в single-tenant режиме.
 * Идемпотентная операция: если тенант уже существует — ничего не делает.
 */
@Component
@ConditionalOnProperty(name = "app.tenant.mode", havingValue = "single")
class SingleTenantInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SingleTenantInitializer.class);

    private final TenantRepository tenantRepository;
    private final TenantProperties props;

    SingleTenantInitializer(TenantRepository tenantRepository, TenantProperties props) {
        this.tenantRepository = tenantRepository;
        this.props = props;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (tenantRepository.findById(props.getDefaultId()).isEmpty()) {
            Tenant tenant = new Tenant(
                    props.getDefaultId(),
                    props.getDefaultName(),
                    "default",
                    "ENTERPRISE"
            );
            tenantRepository.save(tenant);
            log.info("Created default tenant: id={}, name={}", props.getDefaultId(), props.getDefaultName());
        } else {
            log.debug("Default tenant already exists: id={}", props.getDefaultId());
        }
    }
}
