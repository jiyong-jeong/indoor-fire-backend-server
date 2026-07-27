package com.alchera.indoor_fire.service.user_event_check_histories;

import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.repository.EventRepository;
import com.alchera.indoor_fire.database.repository.UserEventCheckHistoriesRespository;
import com.alchera.indoor_fire.database.repository.UserRepository;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class UserEventCheckHistoriesService {
  private final UserEventCheckHistoriesRespository userEventCheckHistoriesRespository;

  private final UserRepository userRepository;

  private final EventRepository eventRespository;

  public UserEventCheckHistoriesService(
      UserEventCheckHistoriesRespository userEventCheckHistoriesRespository,
      UserRepository userRepository,
      EventRepository eventRespository) {
    this.userEventCheckHistoriesRespository = userEventCheckHistoriesRespository;
    this.userRepository = userRepository;
    this.eventRespository = eventRespository;
  }

}
