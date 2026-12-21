package gt.edu.cunoc.academic.identity.features.seedstaff.startup;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import gt.edu.cunoc.academic.identity.domain.Role;
import gt.edu.cunoc.academic.identity.features.seedstaff.application.SeedStaffCommand;
import gt.edu.cunoc.academic.identity.features.seedstaff.application.SeedStaffCommand.StaffAccount;
import gt.edu.cunoc.academic.identity.features.seedstaff.application.SeedStaffResult;
import gt.edu.cunoc.academic.identity.features.seedstaff.application.SeedStaffUseCase;

/**
 * Adaptador de entrada del arranque, como un Endpoint lo es de HTTP: al iniciar la aplicación pide crear las cuentas
 * del personal que falten. Registra solo los roles creados, nunca usuarios ni contraseñas.
 */
@Component
@EnableConfigurationProperties(StaffAccountsProperties.class)
class SeedStaffAtStartup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedStaffAtStartup.class);

    private final SeedStaffUseCase useCase;
    private final StaffAccountsProperties staff;

    SeedStaffAtStartup(SeedStaffUseCase useCase, StaffAccountsProperties staff) {
        this.useCase = useCase;
        this.staff = staff;
    }

    @Override
    public void run(ApplicationArguments args) {
        SeedStaffResult result = useCase.handle(new SeedStaffCommand(List.of(
                account(Role.COORDINATOR, staff.coordinator()),
                account(Role.ASSISTANT, staff.assistant()))));
        if (!result.created().isEmpty()) {
            log.info("Cuentas del personal creadas: {}", result.created());
        }
    }

    private static StaffAccount account(Role role, StaffAccountsProperties.Account account) {
        return new StaffAccount(role, account.username(), account.password());
    }
}
