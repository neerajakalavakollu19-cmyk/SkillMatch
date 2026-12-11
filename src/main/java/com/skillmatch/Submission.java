package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="applications", uniqueConstraints=@UniqueConstraint(columnNames={"job_id","candidate_id"}), indexes=@Index(columnList="status,created"))
public class Submission {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne(optional=false) Job job;
    @ManyToOne(optional=false) Account candidate;
    @Column(nullable=false) String status = "APPLIED";
    Instant created = Instant.now();
}
