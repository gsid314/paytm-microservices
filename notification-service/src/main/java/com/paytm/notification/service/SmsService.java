package com.paytm.notification.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * SMS Service — replace the log statement with your actual SMS provider.
 *
 * Popular options for India:
 *   MSG91:   https://msg91.com
 *   Twilio:  https://twilio.com
 *   AWS SNS: https://aws.amazon.com/sns
 */
@Service @Slf4j
public class SmsService {

    public void send(String phone, String message) {
        // TODO: plug in real SMS provider SDK here
        log.info("SMS → {} : {}", phone, message);
    }
}
