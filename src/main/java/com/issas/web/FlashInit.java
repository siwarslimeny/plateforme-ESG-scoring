package com.issas.web;

import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

@Component
class FlashInit {
    FlashInit(MessageSource ms) { Flash.init(ms); }
}
