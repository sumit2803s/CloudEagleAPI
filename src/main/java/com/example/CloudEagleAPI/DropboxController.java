package com.example.CloudEagleAPI;

import java.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
public class DropboxController {

    @Value("${dropbox.client-id}")
    private String clientId;

    @Value("${dropbox.client-secret}")
    private String clientSecret;

    @Value("${dropbox.redirect-uri}")
    private String redirectUri;

    private String accessToken = "";

    @GetMapping("/")
    public String index() {
        String authUrl = UriComponentsBuilder.fromHttpUrl("https://www.dropbox.com/oauth2/authorize")
                .queryParam("client_id", clientId)
                .queryParam("response_type", "code")
                .queryParam("redirect_uri", redirectUri)
                .toUriString();

        return "<a href='" + authUrl + "'>Authorize Dropbox App</a>";
    }

    @GetMapping("/oauth/callback")
    public String oauthCallback(@RequestParam String code) throws Exception {
        RestTemplate restTemplate = new RestTemplate();

        String credentials = clientId + ":" + clientSecret;
        String basicAuth = Base64.getEncoder().encodeToString(credentials.getBytes());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.add("Authorization", "Basic " + basicAuth);

        String body = "code=" + code + "&grant_type=authorization_code&redirect_uri=" + redirectUri;

        HttpEntity<String> entity = new HttpEntity<>(body, headers);

        ResponseEntity<String> response = restTemplate.exchange(
                "https://api.dropboxapi.com/oauth2/token",
                HttpMethod.POST,
                entity,
                String.class
        );

        JSONObject json = new JSONObject(response.getBody());
        accessToken = json.getString("access_token");

        return "Authorization successful!<br/><a href='/team'>Get List of all users</a>";
    }

    @GetMapping("/team")
    public ResponseEntity<String> getTeamMembersHtml() {
        if (accessToken.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Please authorize first: <a href='/'>Authorize Dropbox App</a>");
        }

        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.setContentType(MediaType.APPLICATION_JSON);

        String requestBody = "{\"limit\": 100}";
        HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    "https://api.dropboxapi.com/2/team/members/list",
                    HttpMethod.POST,
                    entity,
                    String.class
            );

            JSONObject json = new JSONObject(response.getBody());
            JSONArray members = json.getJSONArray("members");

            StringBuilder html = new StringBuilder("<table border='1'><tr><th>Name</th><th>Email</th><th>Status</th><th>Role</th><th>Joined On</th></tr>");

            for (int i = 0; i < members.length(); i++) {
                JSONObject member = members.getJSONObject(i);
                JSONObject profile = member.getJSONObject("profile");

                String displayName = profile.getJSONObject("name").getString("display_name");
                String email = profile.getString("email");
                String status = profile.getJSONObject("status").getString(".tag");
                String role = member.getJSONObject("role").getString(".tag");
                String joined = profile.getString("joined_on");

                html.append("<tr>")
                        .append("<td>").append(displayName).append("</td>")
                        .append("<td>").append(email).append("</td>")
                        .append("<td>").append(status).append("</td>")
                        .append("<td>").append(role).append("</td>")
                        .append("<td>").append(joined).append("</td>")
                        .append("</tr>");
            }

            html.append("</table>");
            return ResponseEntity.ok(html.toString());

        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode())
                    .body(e.getResponseBodyAsString());
        }
    }
}