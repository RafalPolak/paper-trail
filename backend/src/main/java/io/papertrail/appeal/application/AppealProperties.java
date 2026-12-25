package io.papertrail.appeal.application;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param board usernames of everybody who can sit on a panel. They also need the role APPEALS_BOARD. */
@ConfigurationProperties("papertrail.appeals")
record AppealProperties(List<String> board) {}
