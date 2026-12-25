package io.papertrail.documents.application;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param maxResubmissions how often applicants may send documents again before we give up */
@ConfigurationProperties("papertrail.documents")
public record DocumentProperties(Path directory, int maxResubmissions) {}
