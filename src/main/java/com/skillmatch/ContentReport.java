package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="content_reports")
public class ContentReport {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne(optional=false) Account owner;
    @ManyToOne(optional=false) Job job;
    String reason;
    String status = "OPEN";
    String resolution;
    Instant created = Instant.now();
}
