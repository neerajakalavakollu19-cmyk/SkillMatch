package com.skillmatch;

import java.security.Principal;
import java.util.Objects;
import org.springframework.stereotype.Component;
import static com.skillmatch.ApiErrors.*;

@Component
class Access {
    private final Accounts accounts;
    Access(Accounts accounts) { this.accounts=accounts; }
    Account user(Principal principal) {
        return accounts.findById(Long.parseLong(principal.getName())).orElseThrow(ApiErrors::absent);
    }
    static void role(Account user,Role role) {
        if (user.role!=role) throw forbidden("This action requires the "+role.name().toLowerCase()+" role.");
    }
    static void owner(Account user,Account owner) {
        if (!Objects.equals(user.id,owner.id)) throw forbidden("You do not have access to this record.");
    }
    static void verified(Account user) {
        if (!user.verified) throw forbidden("Verify your email to continue.");
    }
}
