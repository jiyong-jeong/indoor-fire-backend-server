package com.alchera.indoor_fire.dto.internal.github;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GitHubWorkflowDispatchDto {
  @JsonProperty("ref")
  private String ref;

  @JsonProperty("inputs")
  private GitHubWorkflowInputsDto inputs;

  public GitHubWorkflowDispatchDto() {
    this.ref = "main";
  }

  public GitHubWorkflowDispatchDto(GitHubWorkflowInputsDto inputs) {
    this.ref = "main";
    this.inputs = inputs;
  }
}