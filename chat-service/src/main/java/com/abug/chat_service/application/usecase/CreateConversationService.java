package com.abug.chat_service.application.usecase;

import com.abug.chat_service.application.dto.CreateConversationResult;
import com.abug.chat_service.application.port.in.CreateConversationUseCase;
import com.abug.chat_service.application.port.in.command.CreateConversationCommand;
import com.abug.chat_service.application.port.out.ConversationRepository;
import com.abug.chat_service.application.port.out.CurrentUserPort;
import com.abug.chat_service.application.port.out.CustomerUserPort;
import com.abug.chat_service.domain.Conversation;
import com.abug.chat_service.domain.ParticipantInfo;
import com.abug.chat_service.domain.valueobject.UserId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.StringJoiner;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CreateConversationService implements CreateConversationUseCase {
    private final CurrentUserPort currentUserPort;
    private final CustomerUserPort customerUserPort;
    private final ConversationRepository conversationRepository;

    @Override
    public CreateConversationResult create(CreateConversationCommand command) {
        UUID userId = currentUserPort.currentUserId();

        CustomerUserPort.Snapshot userCustomer = customerUserPort.getCustomer(UserId.of(userId));
        CustomerUserPort.Snapshot participantCustomer = customerUserPort.getCustomer(command.participantIds().getFirst());

        List<CustomerUserPort.Snapshot> participantCustomers =  List.of(userCustomer, participantCustomer);

        List<String> userIds = participantCustomers.stream()
                .map(CustomerUserPort.Snapshot::userId)
                .sorted()
                .toList();

        String userIdHash = generateParticipantHash(userIds);

        Conversation conversation = conversationRepository.findByParticipantsHash(userIdHash)
                .orElseGet(() -> {
                    List<ParticipantInfo> participantInfos = participantCustomers.stream().map(customer ->
                            ParticipantInfo.create(UserId.of(customer.userId()), customer.username(), customer.firstName(), customer.lastName(), customer.avatar())).toList();

                    return Conversation.create(command.type(), userIdHash, participantInfos);
                });

        conversationRepository.save(conversation);

        return new CreateConversationResult(UserId.of(userId), conversation);
    }

    private String generateParticipantHash(List<String> ids){
        StringJoiner stringJoiner = new StringJoiner("_");
        ids.forEach(stringJoiner::add);
        return stringJoiner.toString();
    }
}
