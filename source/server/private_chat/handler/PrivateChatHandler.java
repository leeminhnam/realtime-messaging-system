package private_chat.handler;

import account.dao.UserDAO;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import file_notification.dao.FileAttachmentDAO;
import private_chat.dao.ConversationDAO;
import private_chat.dao.MessageDAO;
import private_chat.model.Conversation;
import private_chat.model.Message;

import java.io.PrintWriter;
import java.util.List;
import java.util.Map;

public class PrivateChatHandler {
    private static final Gson gson = new Gson();

    // Giới hạn số tin mỗi lần tải lịch sử
    public static final int DEFAULT_HISTORY_LIMIT = 50;
    public static final int MAX_HISTORY_LIMIT = 100;

    // Các action của chat riêng
    public static boolean isPrivateChatAction(String action) {
        return "SEND_PRIVATE_MESSAGE".equalsIgnoreCase(action)
                || "GET_CHAT_HISTORY".equalsIgnoreCase(action)
                || "SEARCH_PRIVATE_MESSAGES".equalsIgnoreCase(action)
                || "MARK_MESSAGES_READ".equalsIgnoreCase(action)
                || "RECALL_PRIVATE_MESSAGE".equalsIgnoreCase(action)
                || "EDIT_PRIVATE_MESSAGE".equalsIgnoreCase(action);
    }

    // Mọi action chat riêng đều cần đăng nhập trước
    public static void handlePrivateChatAction(JsonObject req, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {

        if (currentUsername == null || currentUsername.trim().isEmpty()) {
            sendResponse(writer, "ERROR", "FAILED", "Bạn cần đăng nhập để thực hiện chức năng chat!", null);
            return;
        }

        String action = req.has("action") ? req.get("action").getAsString() : "";
        JsonObject data = req.has("data") && !req.get("data").isJsonNull() ? req.getAsJsonObject("data")
                : new JsonObject();

        switch (action) {
            case "SEND_PRIVATE_MESSAGE":
                handleSendMessage(data, writer, currentUsername, onlineClients);
                break;

            case "RECALL_PRIVATE_MESSAGE":
                handleRecallMessage(data, writer, currentUsername, onlineClients);
                break;

            case "EDIT_PRIVATE_MESSAGE":
                handleEditMessage(data, writer, currentUsername, onlineClients);
                break;

            case "GET_CHAT_HISTORY":
                handleGetChatHistory(data, writer, currentUsername);
                break;

            case "SEARCH_PRIVATE_MESSAGES":
                handleSearchMessages(data, writer, currentUsername);
                break;

            case "MARK_MESSAGES_READ":
                handleMarkMessagesRead(data, writer, currentUsername);
                break;

            default:
                sendResponse(writer, "ERROR", "FAILED", "Hành động chat không hợp lệ!", null);
                break;
        }
    }

    // Lưu tin, phản hồi người gửi, người nhận đang online thì đẩy luôn
    private static void handleSendMessage(JsonObject data, PrintWriter senderWriter, String senderUsername,
            Map<String, PrintWriter> onlineClients) {

        if (!data.has("receiver") || !data.has("content")) {
            sendResponse(senderWriter, "SEND_PRIVATE_MESSAGE_RESPONSE", "FAILED", "Thiếu người nhận hoặc nội dung!", null);
            return;
        }

        String receiverUsername = data.get("receiver").getAsString().trim();
        String content = data.get("content").getAsString().trim();

        if (receiverUsername.isEmpty() || content.isEmpty()) {
            sendResponse(senderWriter, "SEND_PRIVATE_MESSAGE_RESPONSE", "FAILED", "Nội dung tin nhắn không được để trống!", null);
            return;
        }

        if (receiverUsername.equalsIgnoreCase(senderUsername)) {
            sendResponse(senderWriter, "SEND_PRIVATE_MESSAGE_RESPONSE", "FAILED", "Không thể tự gửi tin nhắn cho chính mình!", null);
            return;
        }

        Integer replyToMessageId = parseOptionalReplyId(data);
        if (replyToMessageId != null && replyToMessageId < 0) {
            sendResponse(senderWriter, "SEND_PRIVATE_MESSAGE_RESPONSE", "FAILED", "ID tin nhắn trả lời không hợp lệ!", null);
            return;
        }
        if (replyToMessageId != null) {
            String replyError = validatePrivateReply(senderUsername, receiverUsername, replyToMessageId);
            if (replyError != null) {
                sendResponse(senderWriter, "SEND_PRIVATE_MESSAGE_RESPONSE", "FAILED", replyError, null);
                return;
            }
        }

        System.out.println("[CHAT] Yêu cầu gửi tin: @" + senderUsername + " -> @" + receiverUsername + ": " + content);

        // Tìm hoặc tạo mới đoạn chat giữa 2 người
        Conversation conv = ConversationDAO.getOrCreateConversation(senderUsername, receiverUsername);
        if (conv == null) {
            System.err.println("[CHAT LỖI] Không thể tạo conversation giữa @" + senderUsername + " và @" + receiverUsername);
            sendResponse(senderWriter, "SEND_PRIVATE_MESSAGE_RESPONSE", "FAILED", "Không thể khởi tạo cuộc hội thoại!", null);
            return;
        }

        // Lưu tin nhắn vào CSDL
        Message savedMsg = MessageDAO.saveMessage(conv.getId(), senderUsername, content, replyToMessageId);
        if (savedMsg == null) {
            sendResponse(senderWriter, "SEND_PRIVATE_MESSAGE_RESPONSE", "FAILED", "Lỗi lưu tin nhắn vào CSDL!", null);
            return;
        }

        // Dữ liệu gói tin nhắn
        JsonObject msgData = new JsonObject();
        msgData.addProperty("id", savedMsg.getId());
        msgData.addProperty("conversationId", savedMsg.getConversationId());
        msgData.addProperty("sender", senderUsername);
        msgData.addProperty("receiver", receiverUsername);
        msgData.addProperty("content", savedMsg.getContent());
        msgData.addProperty("sentAt", savedMsg.getSentAt());
        appendReplyFields(msgData, savedMsg);

        // Phản hồi người gửi
        sendResponse(senderWriter, "SEND_PRIVATE_MESSAGE_RESPONSE", "SUCCESS", "Gửi tin nhắn thành công!", msgData);

        // Người nhận đang online thì đẩy tin và thông báo luôn
        PrintWriter receiverWriter = findWriter(onlineClients, receiverUsername);
        if (receiverWriter != null) {
            // Gửi tin vào khung chat
            JsonObject receivePacket = new JsonObject();
            receivePacket.addProperty("action", "RECEIVE_PRIVATE_MESSAGE");
            receivePacket.addProperty("status", "SUCCESS");
            receivePacket.add("data", msgData);
            receiverWriter.println(gson.toJson(receivePacket));

            // Thông báo nổi
            Map<String, String> senderInfo = UserDAO.getUserByUsername(senderUsername);
            String senderFullName = senderInfo != null ? senderInfo.get("fullName") : senderUsername;

            JsonObject notifPacket = new JsonObject();
            notifPacket.addProperty("action", "RECEIVE_NOTIFICATION");
            notifPacket.addProperty("status", "SUCCESS");
            JsonObject notifData = new JsonObject();
            notifData.addProperty("type", "TEXT");
            notifData.addProperty("sender", senderUsername);
            notifData.addProperty("senderFullName", senderFullName);
            String shortContent = content.length() > 40 ? content.substring(0, 40) + "..." : content;
            notifData.addProperty("message", senderFullName + ": " + shortContent);
            notifPacket.add("data", notifData);
            receiverWriter.println(gson.toJson(notifPacket));

            System.out.println("[REALTIME CHAT] Đã chuyển tiếp tin nhắn và thông báo từ @" + senderUsername + " tới @" + receiverUsername);
        } else {
            System.out.println("[OFFLINE CHAT] Người nhận @" + receiverUsername + " đang offline. Đã lưu tin nhắn vào CSDL.");
        }
    }

    private static void handleRecallMessage(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {
        final String response = "RECALL_PRIVATE_MESSAGE_RESPONSE";
        int messageId;
        try {
            messageId = data.has("messageId") ? data.get("messageId").getAsInt() : 0;
        } catch (RuntimeException e) {
            messageId = 0;
        }
        Message message = messageId > 0 ? MessageDAO.getMessageById(messageId) : null;
        if (message == null || !message.getSenderUsername().equalsIgnoreCase(currentUsername)) {
            sendResponse(writer, response, "FAILED", "Không thể thu hồi tin nhắn này!", null);
            return;
        }
        Conversation conversation = ConversationDAO.getConversationById(message.getConversationId());
        if (conversation == null || (!currentUsername.equalsIgnoreCase(conversation.getUser1Username())
                && !currentUsername.equalsIgnoreCase(conversation.getUser2Username()))) {
            sendResponse(writer, response, "FAILED", "Không tìm thấy cuộc hội thoại!", null);
            return;
        }
        int fileId = FileAttachmentDAO.getFileIdByMessage(messageId, message.getConversationId(), 0);
        if (!MessageDAO.recallMessage(messageId, currentUsername)) {
            sendResponse(writer, response, "FAILED", "Tin nhắn đã được thu hồi hoặc không thể cập nhật!", null);
            return;
        }
        String receiver = conversation.getOtherUser(currentUsername);
        JsonObject result = new JsonObject();
        result.addProperty("messageId", messageId);
        result.addProperty("conversationId", message.getConversationId());
        result.addProperty("sender", message.getSenderUsername());
        result.addProperty("receiver", receiver);
        if (fileId > 0) result.addProperty("fileId", fileId);
        sendResponse(writer, response, "SUCCESS", "Đã thu hồi tin nhắn!", result);
        for (Map.Entry<String, PrintWriter> entry : onlineClients.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(receiver)) {
                sendResponse(entry.getValue(), "PRIVATE_MESSAGE_RECALLED", "SUCCESS", "Đã thu hồi tin nhắn!", result);
                break;
            }
        }
    }

    private static void handleEditMessage(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {
        final String response = "EDIT_PRIVATE_MESSAGE_RESPONSE";
        int messageId;
        try {
            messageId = data.has("messageId") ? data.get("messageId").getAsInt() : 0;
        } catch (RuntimeException e) {
            messageId = 0;
        }
        String content = "";
        if (data.has("content") && data.get("content").isJsonPrimitive()
                && data.get("content").getAsJsonPrimitive().isString()) {
            content = data.get("content").getAsString().trim();
        }
        if (content.isEmpty()) {
            sendResponse(writer, response, "FAILED", "Nội dung tin nhắn không được để trống!", null);
            return;
        }
        Message message = messageId > 0 ? MessageDAO.getMessageById(messageId) : null;
        if (message == null || !message.getSenderUsername().equalsIgnoreCase(currentUsername)) {
            sendResponse(writer, response, "FAILED", "Không thể sửa tin nhắn này!", null);
            return;
        }
        Conversation conversation = ConversationDAO.getConversationById(message.getConversationId());
        if (conversation == null || (!currentUsername.equalsIgnoreCase(conversation.getUser1Username())
                && !currentUsername.equalsIgnoreCase(conversation.getUser2Username()))) {
            sendResponse(writer, response, "FAILED", "Không tìm thấy cuộc hội thoại!", null);
            return;
        }
        if (message.isRecalled()) {
            sendResponse(writer, response, "FAILED", "Không thể sửa tin nhắn đã thu hồi!", null);
            return;
        }
        if (FileAttachmentDAO.getFileIdByMessage(messageId, message.getConversationId(), 0) > 0) {
            sendResponse(writer, response, "FAILED", "Chỉ có thể sửa tin nhắn văn bản!", null);
            return;
        }
        if (content.equals(message.getContent())) {
            sendResponse(writer, response, "FAILED", "Nội dung tin nhắn chưa thay đổi!", null);
            return;
        }
        if (!MessageDAO.editMessage(messageId, currentUsername, content)) {
            sendResponse(writer, response, "FAILED", "Không thể cập nhật tin nhắn!", null);
            return;
        }
        String receiver = conversation.getOtherUser(currentUsername);
        JsonObject result = new JsonObject();
        result.addProperty("messageId", messageId);
        result.addProperty("conversationId", message.getConversationId());
        result.addProperty("sender", message.getSenderUsername());
        result.addProperty("receiver", receiver);
        result.addProperty("content", content);
        result.addProperty("isEdited", true);
        sendResponse(writer, response, "SUCCESS", "Đã chỉnh sửa tin nhắn!", result);
        for (Map.Entry<String, PrintWriter> entry : onlineClients.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(receiver)) {
                sendResponse(entry.getValue(), "PRIVATE_MESSAGE_EDITED", "SUCCESS", "Đã chỉnh sửa tin nhắn!", result);
                break;
            }
        }
    }

    // Lấy lịch sử
    private static void handleGetChatHistory(JsonObject data, PrintWriter writer, String currentUsername) {
        if (!data.has("targetUser")) {
            sendResponse(writer, "GET_CHAT_HISTORY_RESPONSE", "FAILED", "Thiếu thông tin người cần lấy tin nhắn!", null);
            return;
        }

        String targetUser = data.get("targetUser").getAsString().trim();
        int beforeId = data.has("beforeId") ? data.get("beforeId").getAsInt() : 0;
        int limit = readHistoryLimit(data);

        Conversation conv = ConversationDAO.getOrCreateConversation(currentUsername, targetUser);
        if (conv == null) {
            sendResponse(writer, "GET_CHAT_HISTORY_RESPONSE", "FAILED", "Không thể tìm cuộc hội thoại!", null);
            return;
        }

        // Lấy tin nhắn cũ
        List<Message> history = MessageDAO.getMessagesByConversationId(conv.getId(), beforeId, limit);

        MessageDAO.markMessagesAsRead(conv.getId(), currentUsername);

        JsonObject resData = new JsonObject();
        resData.addProperty("conversationId", conv.getId());
        resData.addProperty("targetUser", targetUser);
        resData.addProperty("beforeId", beforeId);
        resData.addProperty("hasMore", history.size() == limit);
        resData.add("messages", gson.toJsonTree(history));

        sendResponse(writer, "GET_CHAT_HISTORY_RESPONSE", "SUCCESS", "Tải lịch sử chat thành công!", resData);
    }

    // Tìm kiếm tin nhắn trong hội thoại
    private static void handleSearchMessages(JsonObject data, PrintWriter writer, String currentUsername) {
        final String response = "SEARCH_PRIVATE_MESSAGES_RESPONSE";
        String targetUser = readStringField(data, "targetUser");
        if (targetUser.isEmpty()) {
            sendResponse(writer, response, "FAILED", "Thiếu thông tin người cần tìm tin nhắn!", null);
            return;
        }
        String keyword = readStringField(data, "keyword");
        if (keyword.isEmpty()) {
            sendResponse(writer, response, "FAILED", "Từ khóa tìm kiếm không được để trống!", null);
            return;
        }

        int beforeId = readOptionalInt(data, "beforeId", 0);
        int limit = readHistoryLimit(data);

        Conversation conv = ConversationDAO.findConversation(currentUsername, targetUser);
        List<Message> matches = conv == null
                ? java.util.Collections.emptyList()
                : MessageDAO.searchMessages(conv.getId(), keyword, beforeId, limit + 1);

        boolean hasMore = matches.size() > limit;
        if (hasMore) {
            matches = matches.subList(0, limit);
        }

        JsonObject resData = new JsonObject();
        resData.addProperty("conversationId", conv != null ? conv.getId() : 0);
        resData.addProperty("targetUser", targetUser);
        resData.addProperty("keyword", keyword);
        resData.addProperty("beforeId", beforeId);
        resData.addProperty("hasMore", hasMore);
        resData.add("messages", gson.toJsonTree(matches));

        sendResponse(writer, response, "SUCCESS", "Tìm kiếm tin nhắn thành công!", resData);
    }

    private static String readStringField(JsonObject data, String name) {
        if (data.has(name) && data.get(name).isJsonPrimitive() && data.get(name).getAsJsonPrimitive().isString()) {
            return data.get(name).getAsString().trim();
        }
        return "";
    }

    private static int readOptionalInt(JsonObject data, String name, int defaultValue) {
        if (!data.has(name) || data.get(name).isJsonNull()) {
            return defaultValue;
        }
        try {
            return data.get(name).getAsInt();
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    private static int readHistoryLimit(JsonObject data) {
        int limit = readOptionalInt(data, "limit", DEFAULT_HISTORY_LIMIT);
        if (limit <= 0) {
            return DEFAULT_HISTORY_LIMIT;
        }
        return Math.min(limit, MAX_HISTORY_LIMIT);
    }

    // Client gửi khi đang mở hội thoại mà có tin mới
    private static void handleMarkMessagesRead(JsonObject data, PrintWriter writer, String currentUsername) {
        if (!data.has("conversationId")) {
            return;
        }

        int conversationId = data.get("conversationId").getAsInt();
        int updatedCount = MessageDAO.markMessagesAsRead(conversationId, currentUsername);

        JsonObject resData = new JsonObject();
        resData.addProperty("conversationId", conversationId);
        resData.addProperty("markedCount", updatedCount);

        sendResponse(writer, "MARK_MESSAGES_READ_RESPONSE", "SUCCESS", "Đã đánh dấu đã đọc", resData);
    }

    // Ghi một gói phản hồi
    public static void sendResponse(PrintWriter writer, String action, String status, String message, JsonObject data) {
        JsonObject res = new JsonObject();
        res.addProperty("action", action);
        res.addProperty("status", status);
        res.addProperty("message", message);
        if (data != null) {
            res.add("data", data);
        }
        writer.println(gson.toJson(res));
    }

    // Trả về null nếu không có replyToMessageId; trả về -1 nếu sai kiểu hoặc <= 0; trả về ID hợp lệ (> 0)
    public static Integer parseOptionalReplyId(JsonObject data) {
        if (data == null || !data.has("replyToMessageId") || data.get("replyToMessageId").isJsonNull()) {
            return null;
        }
        try {
            if (!data.get("replyToMessageId").isJsonPrimitive()
                    || !data.get("replyToMessageId").getAsJsonPrimitive().isNumber()) {
                return -1;
            }
            int id = data.get("replyToMessageId").getAsBigDecimal().intValueExact();
            return id > 0 ? id : -1;
        } catch (RuntimeException e) {
            return -1;
        }
    }

    // Kiểm tra tin nhắn được trả lời có nằm trong cùng cuộc hội thoại và chưa bị thu hồi không
    public static String validatePrivateReply(String senderUsername, String receiverUsername, int replyToMessageId) {
        Conversation existingConv = ConversationDAO.findConversation(senderUsername, receiverUsername);
        if (existingConv == null) {
            return "Không tìm thấy tin nhắn cần trả lời trong cuộc hội thoại này!";
        }
        Message target = MessageDAO.getMessageById(replyToMessageId);
        if (target == null || target.getConversationId() != existingConv.getId()) {
            return "Không tìm thấy tin nhắn cần trả lời trong cuộc hội thoại này!";
        }
        if (target.isRecalled()) {
            return "Không thể trả lời tin nhắn đã thu hồi!";
        }
        return null;
    }

    public static void appendReplyFields(JsonObject target, Message msg) {
        if (target == null || msg == null || msg.getReplyToMessageId() == null) {
            return;
        }
        target.addProperty("replyToMessageId", msg.getReplyToMessageId());
        if (msg.getReplyToSender() != null) {
            target.addProperty("replyToSender", msg.getReplyToSender());
        }
        if (msg.getReplyToSenderFullName() != null) {
            target.addProperty("replyToSenderFullName", msg.getReplyToSenderFullName());
        }
        if (msg.getReplyToContent() != null) {
            target.addProperty("replyToContent", msg.getReplyToContent());
        }
        if (msg.getReplyToRecalled() != null) {
            target.addProperty("replyToRecalled", msg.getReplyToRecalled());
        }
    }

    private static PrintWriter findWriter(Map<String, PrintWriter> onlineClients, String username) {
        PrintWriter direct = onlineClients.get(username);
        if (direct != null) {
            return direct;
        }
        for (Map.Entry<String, PrintWriter> entry : onlineClients.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(username)) {
                return entry.getValue();
            }
        }
        return null;
    }
}
