package com.pleysje.service;

import com.pleysje.config.ArsenalProperties;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** Sends e-mail when SMTP is configured (ARSENAL_SMTP_HOST); otherwise does nothing. */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> sender;
    private final Environment env;
    private final ArsenalProperties props;

    public MailService(ObjectProvider<JavaMailSender> sender, Environment env, ArsenalProperties props) {
        this.sender = sender;
        this.env = env;
        this.props = props;
    }

    public boolean enabled() {
        return StringUtils.hasText(env.getProperty("spring.mail.host")) && sender.getIfAvailable() != null;
    }

    /** Sends one plain-text mail. Returns false if it could not be sent. */
    public boolean send(String to, String subject, String body, String replyTo) {
        if (!enabled()) {
            return false;
        }
        try {
            JavaMailSender s = sender.getObject();
            MimeMessage msg = s.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(msg, false, "UTF-8");
            h.setFrom(props.mailFrom());
            h.setTo(to);
            if (StringUtils.hasText(replyTo)) {
                h.setReplyTo(replyTo);
            }
            h.setSubject(subject);
            h.setText(body, false);
            s.send(msg);
            return true;
        } catch (Exception e) {
            log.warn("Could not send e-mail to {}: {}", to, e.getMessage());
            return false;
        }
    }
}
