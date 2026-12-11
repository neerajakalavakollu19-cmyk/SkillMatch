package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="accounts")
public class Account {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @Column(nullable=false, unique=true) String email;
    @Column(nullable=false) String name;
    @Column(nullable=false) String password;
    @Enumerated(EnumType.STRING) @Column(nullable=false) Role role;
    boolean verified;
    boolean enabled = true;
    int tokenVersion;
    Instant created = Instant.now();
}
