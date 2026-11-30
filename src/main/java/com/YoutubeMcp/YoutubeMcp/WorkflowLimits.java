package com.YoutubeMcp.YoutubeMcp;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Deployment-wide ceilings for candidate discovery and account pagination. */
@ConfigurationProperties("youtube.workflow")
public record WorkflowLimits(@DefaultValue("50") int maxCandidates, @DefaultValue("2") int maxPages) {
    public static final WorkflowLimits DEFAULT = new WorkflowLimits(50, 2);

    public WorkflowLimits {
        if (maxCandidates < 1 || maxCandidates > 50) {
            throw new IllegalArgumentException("youtube.workflow.max-candidates must be between 1 and 50");
        }
        if (maxPages < 1 || maxPages > 2) {
            throw new IllegalArgumentException("youtube.workflow.max-pages must be 1 or 2");
        }
    }
}
