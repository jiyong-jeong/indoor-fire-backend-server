package com.alchera.indoor_fire.service.github;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import com.alchera.indoor_fire.dto.internal.github.GitHubWorkflowDispatchDto;
import com.alchera.indoor_fire.dto.internal.github.GitHubWorkflowInputsDto;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class GitHubActionsService {

    @Value("${github.token}")
    private String gitHubToken;

    private static final String GITHUB_API_URL = "https://api.github.com/repos/AlcheraInc/firescout-3.0-utils/actions/workflows/update-device-token.yaml/dispatches";

    private final WebClient webClient;

    public GitHubActionsService() {
        this.webClient = WebClient.builder()
            .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github.v3+json")
            .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .build();
    }

    public String triggerDeviceUpdate(String targetHost, String sshUser, String sshPassword, 
                                     String scriptPath, String cloudApiToken) throws FireScoutError {
        try {
            GitHubWorkflowInputsDto inputs = new GitHubWorkflowInputsDto(
                targetHost, sshUser, sshPassword, scriptPath, cloudApiToken);
            
            GitHubWorkflowDispatchDto payload = new GitHubWorkflowDispatchDto(inputs);

            String response = webClient.post()
                .uri(GITHUB_API_URL)
                .header(HttpHeaders.AUTHORIZATION, "token " + gitHubToken)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(String.class)
                .block();

            log.info("GitHub Actions workflow triggered successfully for host: {}", targetHost);
            return "Workflow triggered successfully";

        } catch (WebClientResponseException e) {
            log.error("Failed to trigger GitHub Actions workflow. Status: {}, Body: {}", 
                     e.getStatusCode(), e.getResponseBodyAsString());
            throw new FireScoutError(BaseResponseEnumCode.CODE_10);
        } catch (Exception e) {
            log.error("Unexpected error while triggering GitHub Actions workflow", e);
            throw new FireScoutError(BaseResponseEnumCode.CODE_10);
        }
    }
}