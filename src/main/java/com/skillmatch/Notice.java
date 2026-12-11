package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="notifications")
public class Notice {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne(optional=false) Account owner;
    String message;
    boolean seen;
    Instant created = Instant.now();
}
