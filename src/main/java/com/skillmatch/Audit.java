package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="audit_logs", indexes=@Index(columnList="created"))
public class Audit {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne Account actor;
    String action;
    String subjectType;
    Long subjectId;
    String reason;
    Instant created = Instant.now();
}
