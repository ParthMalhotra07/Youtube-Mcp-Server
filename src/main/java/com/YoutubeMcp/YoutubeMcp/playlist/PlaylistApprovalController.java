package com.YoutubeMcp.YoutubeMcp.playlist;

import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.ProposalException;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Reference;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

@RestController
@Profile("youtube")
@RequestMapping("/playlist-proposals/{proposalId}/{revision}")
public class PlaylistApprovalController {

    private final PlaylistWorkflow workflow;

    public PlaylistApprovalController(PlaylistWorkflow workflow) {
        this.workflow = workflow;
    }

    @GetMapping
    public ResponseEntity<String> review(@PathVariable UUID proposalId, @PathVariable UUID revision,
                                         Authentication authentication, HttpServletRequest request) {
        String principal = browserPrincipal(authentication);
        try {
            var proposal = workflow.read(principal, proposalId);
            if (!proposal.reference().revision().equals(revision)) {
                return page(HttpStatus.CONFLICT, "<h1>This preview has changed</h1><p>Open the latest approval link.</p>");
            }
            var csrf = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
            var preview = proposal.preview();
            var spec = preview.request();
            var content = new StringBuilder("<h1>Review private YouTube playlist</h1>")
                    .append("<h2>").append(safe(spec.title())).append("</h2>")
                    .append("<p>Target channel: ").append(safe(spec.targetAccount())).append("</p>")
                    .append("<p>Topic: ").append(safe(spec.topic())).append("</p>")
                    .append("<p>Target: ").append(spec.targetDurationSeconds()).append(" seconds. Maximum video: ")
                    .append(spec.maxVideoDurationSeconds()).append(" seconds. Audio language: ")
                    .append(spec.preferredLanguage() == null ? "Any" : safe(spec.preferredLanguage())).append(".</p>")
                    .append("<p>Total: ").append(preview.totalDurationSeconds()).append(" seconds. Shortfall: ")
                    .append(preview.shortfallSeconds()).append(" seconds.</p><ol>");
            for (var video : preview.videos()) {
                content.append("<li>").append(safe(video.title())).append(" (").append(safe(video.videoId()))
                        .append(", ").append(video.durationSeconds()).append(" seconds)</li>");
            }
            content.append("</ol><form method=\"post\"><input type=\"hidden\" name=\"")
                    .append(safe(csrf.getParameterName())).append("\" value=\"").append(safe(csrf.getToken()))
                    .append("\"><button name=\"decision\" value=\"approve\">Approve this playlist</button> ")
                    .append("<button name=\"decision\" value=\"cancel\">Cancel proposal</button></form>");
            return page(HttpStatus.OK, content.toString());
        } catch (ProposalException failure) {
            return proposalError(failure);
        }
    }

    @PostMapping
    public ResponseEntity<String> respond(@PathVariable UUID proposalId, @PathVariable UUID revision,
                                          @RequestParam String decision, Authentication authentication) {
        String principal = browserPrincipal(authentication);
        if (!"approve".equals(decision) && !"cancel".equals(decision)) {
            return page(HttpStatus.BAD_REQUEST, "<h1>Choose Approve or Cancel</h1>");
        }
        try {
            boolean approved = "approve".equals(decision);
            workflow.respond(principal, new Reference(proposalId, revision), approved);
            return page(HttpStatus.OK, approved
                    ? "<h1>Playlist approved</h1><p>Return to the MCP client to create the approved playlist.</p>"
                    : "<h1>Proposal cancelled</h1>");
        } catch (ProposalException failure) {
            return proposalError(failure);
        }
    }

    private static String browserPrincipal(Authentication authentication) {
        if (!(authentication instanceof OAuth2AuthenticationToken oauth) || !oauth.isAuthenticated()
                || !"google".equals(oauth.getAuthorizedClientRegistrationId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return oauth.getName();
    }

    private static ResponseEntity<String> proposalError(ProposalException failure) {
        HttpStatus status = switch (failure.error()) {
            case UNKNOWN_OR_UNAUTHORISED -> HttpStatus.NOT_FOUND;
            case EXPIRED -> HttpStatus.GONE;
            case STORAGE_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            default -> HttpStatus.CONFLICT;
        };
        return page(status, "<h1>" + safe(failure.getMessage()) + "</h1>");
    }

    private static ResponseEntity<String> page(HttpStatus status, String content) {
        return ResponseEntity.status(status).contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
                .header("Cache-Control", "no-store").header("Referrer-Policy", "no-referrer")
                .header("Content-Security-Policy", "default-src 'none'; form-action 'self'; frame-ancestors 'none'")
                .body("<!doctype html><html lang=\"en\"><meta charset=\"utf-8\"><title>Playlist approval</title>"
                        + "<main>" + content + "</main></html>");
    }

    private static String safe(String text) {
        return HtmlUtils.htmlEscape(text);
    }
}
