package com.alchera.indoor_fire.dto.request.internal.client;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestDeleteAdminClientListDto {

  @NotEmpty(message = "Client IDs cannot be empty")
  @Size(max = 100, message = "Cannot delete more than 100 clients at once")
  private List<UUID> clientIds;
}
