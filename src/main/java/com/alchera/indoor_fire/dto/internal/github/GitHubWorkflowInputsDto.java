package com.alchera.indoor_fire.dto.internal.github;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GitHubWorkflowInputsDto {
  @JsonProperty("target_host")
  private String targetHost;

  @JsonProperty("ssh_user")
  private String sshUser;

  @JsonProperty("ssh_password")
  private String sshPassword;

  @JsonProperty("script_path")
  private String scriptPath;

  @JsonProperty("cloud_api_token")
  private String cloudApiToken;

  @JsonProperty("force_restart")
  private Boolean forceRestart;

  public GitHubWorkflowInputsDto() {
    this.forceRestart = true;
  }

  public GitHubWorkflowInputsDto(String targetHost, String sshUser, String sshPassword, 
                                String scriptPath, String cloudApiToken) {
    this.targetHost = targetHost;
    this.sshUser = sshUser;
    this.sshPassword = sshPassword;
    this.scriptPath = scriptPath;
    this.cloudApiToken = cloudApiToken;
    this.forceRestart = true;
  }
}