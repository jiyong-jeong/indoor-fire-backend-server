package com.alchera.indoor_fire.service.event_check;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.UserEventCheckHistories;
import com.alchera.indoor_fire.database.repository.EventRepository;
import com.alchera.indoor_fire.database.repository.UserEventCheckHistoriesRespository;
import com.alchera.indoor_fire.database.repository.UserRepository;

@Service
public class UserEventCheckService {
  private final UserEventCheckHistoriesRespository userEventCheckHistoriesRespository;
  private final UserRepository userRepository;
  private final EventRepository eventRepository;

  public UserEventCheckService(
      UserRepository userRepository,
      EventRepository eventRepository,
      UserEventCheckHistoriesRespository userEventCheckHistoriesRespository) {
    this.userRepository = userRepository;
    this.eventRepository = eventRepository;
    this.userEventCheckHistoriesRespository = userEventCheckHistoriesRespository;
  }

  public Boolean checkEvent(UUID userId, UUID eventId) {

    UserEventCheckHistories isCheck = userEventCheckHistoriesRespository.findByUserIdAndEventId(userId, eventId);

    if (isCheck != null)
      return true;

    LocalDateTime now = LocalDateTime.now();
    UserEventCheckHistories userEventCheckHistories = new UserEventCheckHistories();
    userEventCheckHistories.setUser(userRepository.findById(userId).get());
    userEventCheckHistories.setEvent(eventRepository.findById(eventId).get());
    userEventCheckHistories.setCheckTime(now);

    userEventCheckHistoriesRespository.save(userEventCheckHistories);

    return false;
  }
}
