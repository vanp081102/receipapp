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

    private static final String SENDER_EMAIL = "vanphuochtk123456@gmail.com"; 
    private static final String SENDER_PASSWORD = "xxzr amsw hydy njpm";

    public static void sendOTP(String recipientEmail, String otp, EmailCallback callback) {
        Properties properties = new Properties();
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.starttls.enable", "true");
        properties.put("mail.smtp.host", "smtp.gmail.com");
        properties.put("mail.smtp.port", "587");
        
        // Quan trọng: Thêm thuộc tính này để tránh lỗi NoClassDefFoundError java.awt.datatransfer.Transferable trên Android
        properties.put("mail.mime.address.strict", "false");

        Session session = Session.getInstance(properties, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(SENDER_EMAIL, SENDER_PASSWORD);
            }
        });

        new Thread(() -> {
            try {
                // Thiết lập lại Thread Context ClassLoader để tránh lỗi nạp lớp Mailcap
                Thread.currentThread().setContextClassLoader(EmailSender.class.getClassLoader());
                
                MimeMessage message = new MimeMessage(session);
                message.setFrom(new InternetAddress(SENDER_EMAIL));
                message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientEmail));
                message.setSubject("Mã xác minh CookApp của bạn");
                message.setText("Chào bạn,\n\nMã xác minh (OTP) của bạn là: " + otp + 
                               "\n\nMã này sẽ hết hạn sau 3 phút. Vui lòng không chia sẻ mã này với bất kỳ ai.\n\nTrân trọng,\nRecipe App Team");

                Transport.send(message);
                if (callback != null) callback.onSuccess();
            } catch (Exception e) {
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
