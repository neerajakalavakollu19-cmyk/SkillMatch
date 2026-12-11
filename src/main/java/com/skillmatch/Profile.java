package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="profiles")
public class Profile {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @OneToOne(optional=false) @JoinColumn(unique=true) Account owner;
    @Lob String details = "{}";
    boolean active;
    boolean deactivated;
    Long resumeId;
}
