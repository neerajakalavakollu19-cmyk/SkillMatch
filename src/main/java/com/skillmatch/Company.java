package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="companies")
public class Company {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne(optional=false) Account owner;
    @Column(nullable=false) String name;
    @Lob String details;
    @Column(nullable=false) String status = "DRAFT";
    String reason;
    Instant reviewed;
    @ManyToOne Account reviewer;
}
