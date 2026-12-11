package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="application_history")
public class History {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne(optional=false) Submission application;
    @ManyToOne(optional=false) Account actor;
    String previousStatus;
    String newStatus;
    String reason;
    Instant created = Instant.now();
}
