package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="account_tokens")
public class AccountToken {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne(optional=false) Account owner;
    @Column(unique=true,nullable=false) String digest;
    String purpose;
    Instant expires;
    boolean consumed;
}
