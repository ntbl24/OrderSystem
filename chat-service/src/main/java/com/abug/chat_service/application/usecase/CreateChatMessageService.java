package com.abug.chat_service.application.usecase;

import com.abug.chat_service.application.dto.CreateChatMessageResult;
import com.abug.chat_service.application.dto.Message;
import com.abug.chat_service.application.port.in.CreateChatMessageUseCase;
import com.abug.chat_service.application.port.in.command.CreateChatMessageCommand;
import com.abug.chat_service.application.port.in.command.SendMessageCommand;
import com.abug.chat_service.application.port.out.ChatMessageRepository;
import com.abug.chat_service.application.port.out.ConversationRepository;
import com.abug.chat_service.application.port.out.CurrentUserPort;
import com.abug.chat_service.application.port.out.CustomerUserPort;
import com.abug.chat_service.common.exception.AppException;
import com.abug.chat_service.common.exception.ErrorCode;
import com.abug.chat_service.domain.ChatMessage;
import com.abug.chat_service.domain.Conversation;
import com.abug.chat_service.domain.ParticipantInfo;
import com.abug.chat_service.domain.valueobject.UserId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.List;


@Service
@RequiredArgsConstructor
public class CreateChatMessageService implements CreateChatMessageUseCase {
    private final CurrentUserPort currentUserPort;
    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final CustomerUserPort customerUserPort;
    private final SendMessageService sendMessageService;

    @Override
    public CreateChatMessageResult create(CreateChatMessageCommand command) {
        UserId userId = UserId.of(currentUserPort.currentUserId());
        Conversation conversation = conversationRepository.findById(command.conversationId())
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        conversation.getParticipants().stream()
                .filter(participantInfo -> userId.equals(participantInfo.getUserId()))
                .findAny()
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));

        CustomerUserPort.Snapshot userCustomer = customerUserPort.getCustomer(userId);

        ParticipantInfo userInfo = ParticipantInfo.create(userId, userCustomer.username(), userCustomer.firstName(), userCustomer.lastName(), userCustomer.avatar());

        ChatMessage chatMessage = ChatMessage.create(command.conversationId(), command.message(), userInfo);
        chatMessage = chatMessageRepository.save(chatMessage);

        List<UserId> userIds = conversation.getParticipants().stream().map(ParticipantInfo::getUserId).toList();

        Message message = Message.builder()
                .conversationId(chatMessage.getConversationId().toString())
                .message(command.message())
                .sender(chatMessage.getSender())
                .createdDate(chatMessage.getCreatedDate())
                .build();

        sendMessageService.sendMessageToUserId(new SendMessageCommand(userIds, message));
        return new CreateChatMessageResult(userId, chatMessage);
    }
}
