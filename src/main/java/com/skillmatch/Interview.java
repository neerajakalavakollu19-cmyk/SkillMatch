package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="interviews")
public class Interview {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne(optional=false) Submission application;
    Instant starts;
    String zone;
    String mode;
    String venue;
    @Lob String instructions;
    @Lob String feedback;
    String reason;
    String status = "SCHEDULED";
    boolean reminded;
    Instant created = Instant.now();
}
