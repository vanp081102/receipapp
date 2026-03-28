package com.example.myapplication.model;

import java.util.Properties;
import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;

public class EmailSender {

    // THAY ĐỔI THÔNG TIN Ở ĐÂY
    private static final String SENDER_EMAIL = "cookapp.otp@gmail.com"; 
    private static final String SENDER_PASSWORD = "vaxy hdxw jvwa bqyx"; // Mật khẩu ứng dụng (App Password)

    public static void sendOTP(String recipientEmail, String otp, EmailCallback callback) {
        Properties properties = new Properties();
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.starttls.enable", "true");
        properties.put("mail.smtp.host", "smtp.gmail.com");
        properties.put("mail.smtp.port", "587");

        Session session = Session.getInstance(properties, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(SENDER_EMAIL, SENDER_PASSWORD);
            }
        });

        new Thread(() -> {
            try {
                Message message = new MimeMessage(session);
                message.setFrom(new InternetAddress(SENDER_EMAIL));
                message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientEmail));
                message.setSubject("Mã xác minh CookApp của bạn");
                message.setText("Chào bạn,\n\nMã xác minh (OTP) của bạn là: " + otp + 
                               "\n\nMã này sẽ hết hạn sau 3 phút. Vui lòng không chia sẻ mã này với bất kỳ ai.\n\nTrân trọng,\nCookApp Team");

                Transport.send(message);
                if (callback != null) callback.onSuccess();
            } catch (MessagingException e) {
                e.printStackTrace();
                if (callback != null) callback.onFailure(e.getMessage());
            }
        }).start();
    }

    public interface EmailCallback {
        void onSuccess();
        void onFailure(String error);
    }
}
