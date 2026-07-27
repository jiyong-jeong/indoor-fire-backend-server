package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "user_event_check_histories", uniqueConstraints = {
    @UniqueConstraint(columnNames = { "user_id", "event_id" })
})
@Getter
@Setter
public class UserEventCheckHistories {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne
  @JoinColumn(name = "user_id", nullable = true)
  private User user;

  @ManyToOne
  @JoinColumn(name = "event_id", nullable = true)
  private Event event;

  @Column(name = "check_time", nullable = false)
  private LocalDateTime checkTime;
}
