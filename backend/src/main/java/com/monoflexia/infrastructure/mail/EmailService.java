package com.monoflexia.infrastructure.mail;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    public void sendVerificationEmail(String to, String username, String verificationUrl) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("noreply@monoflexia.com");
        message.setTo(to);
        message.setSubject("Verify your MonoFlexia account");
        message.setText("""
                Hi %s,

                Please verify your email address by clicking the link below:

                %s

                This link expires in 24 hours.

                If you did not register, you can safely ignore this email.

                — The MonoFlexia team
                """.formatted(username, verificationUrl));

        mailSender.send(message);
        log.info("MAIL_VERIFICATION_SENT to={}", to);
    }
}
