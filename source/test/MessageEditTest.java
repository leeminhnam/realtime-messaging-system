import com.google.gson.JsonObject;
import database.DatabaseManager;
import file_notification.handler.FileNotificationHandler;
import group_chat.dao.GroupDAO;
import group_chat.dao.GroupMessageDAO;
import group_chat.handler.GroupChatHandler;
import private_chat.dao.ConversationDAO;
import private_chat.dao.MessageDAO;
import private_chat.handler.PrivateChatHandler;
import private_chat.model.ChatMessage;
import private_chat.view.ChatInputPanel;
import private_chat.view.MessageListPanel;
import testutil.TestSupport;
import testutil.TestSupport.Capture;

import javax.swing.*;
import java.awt.*;
import java.io.PrintWriter;
import java.util.*;

import static testutil.TestSupport.*;

public class MessageEditTest {
    public static void main(String[] args) throws Exception {
        TestSupport.initTempDb();
        run();
        System.exit(TestSupport.summary());
    }

    public static void run() throws Exception {
        section("MESSAGE EDIT");
        registerUsers("ed_ann", "ed_bao", "ed_cuong", "ed_out");
        testMigration();
        Map<String, PrintWriter> online = new HashMap<>();
        Capture receiver = new Capture();
        Capture member = new Capture();
        online.put("ED_BAO", receiver.writer);
        online.put("ed_cuong", member.writer);

        int conv = ConversationDAO.getOrCreateConversation("ed_ann", "ed_bao").getId();
        int privateId = MessageDAO.saveMessage(conv, "ed_ann", "Nội dung gốc").getId();
        int groupId = GroupDAO.createGroup("Edit test", "ed_ann", Arrays.asList("ed_bao", "ed_cuong"));
        int groupMessageId = GroupMessageDAO.saveMessage(groupId, "ed_ann", "Tin nhóm gốc").getId();

        check("private: người khác không được sửa", failed(edit(false, privateId, "Sửa trộm", "ed_bao", online)));
        check("private: chưa đăng nhập bị từ chối", failed(edit(false, privateId, "Mới", null, online)));
        check("private: ID không tồn tại bị từ chối", failed(edit(false, 999999, "Mới", "ed_ann", online)));
        check("private: nội dung rỗng bị từ chối", failed(edit(false, privateId, "   ", "ed_ann", online)));
        check("private: request thiếu content bị từ chối", invalidEdit(false, "{\"messageId\":" + privateId + "}", online));
        check("group: request ID sai kiểu bị từ chối", invalidEdit(true, "{\"messageId\":\"abc\",\"content\":\"ok\"}", online));
        check("private: nội dung không đổi bị từ chối", failed(edit(false, privateId, "Nội dung gốc", "ed_ann", online)));
        check("private: chưa đánh dấu đã sửa sau yêu cầu lỗi",
                "Nội dung gốc".equals(MessageDAO.getMessageById(privateId).getContent())
                && !MessageDAO.getMessageById(privateId).isEdited());

        receiver.clear();
        JsonObject edited = edit(false, privateId, "Nội dung đã sửa", "ed_ann", online);
        check("private: người gửi sửa thành công",
                isStatus(edited, "EDIT_PRIVATE_MESSAGE_RESPONSE", "SUCCESS")
                && "Nội dung đã sửa".equals(edited.getAsJsonObject("data").get("content").getAsString())
                && edited.getAsJsonObject("data").get("isEdited").getAsBoolean());
        check("private: CSDL cập nhật nội dung và cờ is_edited",
                "Nội dung đã sửa".equals(MessageDAO.getMessageById(privateId).getContent())
                && MessageDAO.getMessageById(privateId).isEdited());
        check("private: thông báo realtime đúng ID và nội dung, tra username không phân biệt hoa thường",
                receiver.find("PRIVATE_MESSAGE_EDITED") != null
                && receiver.find("PRIVATE_MESSAGE_EDITED").getAsJsonObject("data").get("messageId").getAsInt() == privateId
                && "Nội dung đã sửa".equals(receiver.find("PRIVATE_MESSAGE_EDITED").getAsJsonObject("data").get("content").getAsString()));
        check("private: cho phép sửa nhiều lần",
                isStatus(edit(false, privateId, "Nội dung lần 2", "ed_ann", online), "EDIT_PRIVATE_MESSAGE_RESPONSE", "SUCCESS")
                && "Nội dung lần 2".equals(MessageDAO.getMessageById(privateId).getContent()));
        checkHistory(false, conv, groupId, privateId, "Nội dung lần 2");

        int recalledPrivateId = MessageDAO.saveMessage(conv, "ed_ann", "Sắp thu hồi").getId();
        MessageDAO.recallMessage(recalledPrivateId, "ed_ann");
        check("private: tin đã thu hồi không được sửa", failed(edit(false, recalledPrivateId, "Sửa lại", "ed_ann", online)));

        check("group: thành viên khác không được sửa", failed(edit(true, groupMessageId, "Sửa trộm", "ed_bao", online)));
        check("group: người ngoài không được sửa", failed(edit(true, groupMessageId, "Sửa trộm", "ed_out", online)));
        check("group: nội dung không đổi bị từ chối", failed(edit(true, groupMessageId, "Tin nhóm gốc", "ed_ann", online)));
        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i < GroupChatHandler.MAX_MESSAGE_LENGTH + 1; i++) tooLong.append('a');
        check("group: quá giới hạn độ dài bị từ chối", failed(edit(true, groupMessageId, tooLong.toString(), "ed_ann", online)));

        receiver.clear();
        member.clear();
        JsonObject groupEdited = edit(true, groupMessageId, "Tin nhóm đã sửa", "ed_ann", online);
        check("group: người gửi sửa thành công",
                isStatus(groupEdited, "EDIT_GROUP_MESSAGE_RESPONSE", "SUCCESS")
                && "Tin nhóm đã sửa".equals(groupEdited.getAsJsonObject("data").get("content").getAsString())
                && groupEdited.getAsJsonObject("data").get("isEdited").getAsBoolean());
        check("group: tất cả thành viên online nhận GROUP_MESSAGE_EDITED",
                receiver.find("GROUP_MESSAGE_EDITED") != null
                && member.find("GROUP_MESSAGE_EDITED") != null
                && "Tin nhóm đã sửa".equals(member.find("GROUP_MESSAGE_EDITED").getAsJsonObject("data").get("content").getAsString()));
        check("group: CSDL cập nhật nội dung và cờ is_edited",
                "Tin nhóm đã sửa".equals(GroupMessageDAO.getMessageById(groupMessageId).getContent())
                && GroupMessageDAO.getMessageById(groupMessageId).isEdited());
        checkHistory(true, conv, groupId, groupMessageId, "Tin nhóm đã sửa");

        int recalledGroupId = GroupMessageDAO.saveMessage(groupId, "ed_ann", "Sắp thu hồi nhóm").getId();
        GroupMessageDAO.recallMessage(recalledGroupId, "ed_ann");
        check("group: tin đã thu hồi không được sửa", failed(edit(true, recalledGroupId, "Sửa lại", "ed_ann", online)));

        for (boolean group : new boolean[]{false, true}) {
            for (String type : new String[]{"IMAGE", "AUDIO", "VIDEO", "FILE"}) {
                testMediaBlocked(group, type, groupId, online);
            }
        }

        int departedMessage = GroupMessageDAO.saveMessage(groupId, "ed_bao", "Tin trước khi rời nhóm").getId();
        GroupDAO.removeMember(groupId, "ed_bao");
        check("group: đã rời nhóm không được sửa", failed(edit(true, departedMessage, "Sửa sau khi rời", "ed_bao", online)));

        testClient();
    }

    private static void testMigration() throws Exception {
        int conv = ConversationDAO.getOrCreateConversation("ed_out", "ed_cuong").getId();
        int id = MessageDAO.saveMessage(conv, "ed_out", "Dữ liệu DB cũ").getId();
        try (java.sql.Connection conn = DatabaseManager.getConnection();
                java.sql.Statement stmt = conn.createStatement()) {
            stmt.execute("ALTER TABLE messages DROP COLUMN is_edited");
            stmt.execute("ALTER TABLE group_messages DROP COLUMN is_edited");
        }
        DatabaseManager.initDatabase();
        DatabaseManager.initDatabase();
        check("migration: thêm cột is_edited vào DB cũ, giữ dữ liệu và chạy lại an toàn",
                "Dữ liệu DB cũ".equals(MessageDAO.getMessageById(id).getContent())
                && !MessageDAO.getMessageById(id).isEdited());
    }

    private static boolean invalidEdit(boolean group, String json, Map<String, PrintWriter> online) {
        Capture out = new Capture();
        String action = group ? "EDIT_GROUP_MESSAGE" : "EDIT_PRIVATE_MESSAGE";
        if (group) GroupChatHandler.handleGroupChatAction(request(action, json), out.writer, "ed_ann", online);
        else PrivateChatHandler.handlePrivateChatAction(request(action, json), out.writer, "ed_ann", online);
        return failed(out.last());
    }

    private static JsonObject edit(boolean group, int id, String content, String username, Map<String, PrintWriter> online) {
        Capture out = new Capture();
        JsonObject data = new JsonObject();
        data.addProperty("messageId", id);
        data.addProperty("content", content);
        JsonObject req = new JsonObject();
        req.addProperty("action", group ? "EDIT_GROUP_MESSAGE" : "EDIT_PRIVATE_MESSAGE");
        req.add("data", data);
        if (group) GroupChatHandler.handleGroupChatAction(req, out.writer, username, online);
        else PrivateChatHandler.handlePrivateChatAction(req, out.writer, username, online);
        return out.last();
    }

    private static boolean failed(JsonObject response) {
        return response != null && "FAILED".equals(response.get("status").getAsString());
    }

    private static void checkHistory(boolean group, int conv, int groupId, int messageId, String expectedContent) {
        Capture out = new Capture();
        if (group) GroupChatHandler.handleGroupChatAction(request("GET_GROUP_HISTORY", "{\"groupId\":" + groupId + "}"), out.writer, "ed_cuong", new HashMap<>());
        else PrivateChatHandler.handlePrivateChatAction(request("GET_CHAT_HISTORY", "{\"targetUser\":\"ed_ann\"}"), out.writer, "ed_bao", new HashMap<>());
        JsonObject msg = out.last().getAsJsonObject("data").getAsJsonArray("messages").get(0).getAsJsonObject();
        check((group ? "group" : "private") + ": lịch sử giữ nội dung mới và trạng thái đã chỉnh sửa",
                msg.get("id").getAsInt() == messageId
                && msg.get("isEdited").getAsBoolean()
                && expectedContent.equals(msg.get("content").getAsString()));
        if (group) {
            JsonObject paged = GroupChatHandler.messageToJson(GroupMessageDAO.getHistory(groupId, messageId + 1, 1).get(0));
            check("group: phân trang giữ trạng thái đã chỉnh sửa",
                    paged.get("isEdited").getAsBoolean() && expectedContent.equals(paged.get("content").getAsString()));
        } else {
            check("private: phân trang giữ trạng thái đã chỉnh sửa",
                    MessageDAO.getMessagesByConversationId(conv, messageId + 1, 1).get(0).isEdited());
        }
    }

    private static void testMediaBlocked(boolean group, String type, int groupId, Map<String, PrintWriter> online) {
        String label = (group ? "group " : "private ") + type;
        JsonObject data = new JsonObject();
        data.addProperty(group ? "groupId" : "receiver", group ? String.valueOf(groupId) : "ed_bao");
        data.addProperty("fileName", "test.bin");
        data.addProperty("fileType", type);
        data.addProperty("base64Data", Base64.getEncoder().encodeToString(new byte[]{1, 2, 3}));
        Capture upload = new Capture();
        JsonObject req = new JsonObject();
        req.addProperty("action", group ? "SEND_GROUP_FILE" : "SEND_FILE");
        req.add("data", data);
        FileNotificationHandler.handleFileNotificationAction(req, upload.writer, "ed_ann", online);
        int messageId = upload.last().getAsJsonObject("data").get("id").getAsInt();
        check(label + ": không được sửa tin nhắn tệp", failed(edit(group, messageId, "Ghi đè", "ed_ann", online)));
    }

    private static boolean containsText(Component component, String text) {
        if (component instanceof JLabel && ((JLabel) component).getText().contains(text)) return true;
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                if (containsText(child, text)) return true;
            }
        }
        return false;
    }

    private static void testClient() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JsonObject data = request("dummy",
                    "{\"id\":51,\"sender\":\"ed_ann\",\"content\":\"Bản đã sửa\",\"sentAt\":\"2026-12-04 10:00:00\",\"isEdited\":true}")
                    .getAsJsonObject("data");
            ChatMessage edited = ChatMessage.fromJson(data, "ed_ann");
            MessageListPanel panel = new MessageListPanel();
            panel.setMessages(Collections.singletonList(edited), false);
            check("client: lịch sử render nội dung đã sửa và nhãn đã chỉnh sửa",
                    containsText(panel, "Bản đã sửa") && containsText(panel, "đã chỉnh sửa"));

            ChatMessage live = new ChatMessage(52, 1, "ed_ann", "ed_bao", "Bản cũ", "2026-12-04 10:01:00", true, false);
            panel.clearMessages();
            panel.setMessages(Collections.singletonList(live), false);
            panel.editMessage(52, "Bản mới");
            check("client: cập nhật trực tiếp nội dung và nhãn đã chỉnh sửa",
                    live.isEdited() && containsText(panel, "Bản mới") && !containsText(panel, "Bản cũ")
                    && containsText(panel, "đã chỉnh sửa"));

            panel.recallMessage(52);
            check("client: thu hồi sau khi sửa hiện dòng thu hồi và ẩn nhãn sửa",
                    containsText(panel, "Tin nhắn đã được thu hồi") && !containsText(panel, "đã chỉnh sửa"));

            panel.editMessage(52, "Không được ghi đè");
            check("client: bỏ qua sự kiện sửa trên tin đã thu hồi",
                    containsText(panel, "Tin nhắn đã được thu hồi") && !containsText(panel, "Không được ghi đè"));

            ChatMessage lateHistory = new ChatMessage(53, 1, "ed_ann", "ed_bao", "Cũ", "2026-12-04 10:02:00", true, false);
            panel.clearMessages();
            panel.editMessage(53, "Mới hơn");
            panel.setMessages(Collections.singletonList(lateHistory), false);
            check("client: lịch sử đến muộn giữ nội dung đã sửa",
                    lateHistory.isEdited() && containsText(panel, "Mới hơn") && containsText(panel, "đã chỉnh sửa"));

            ChatInputPanel input = new ChatInputPanel();
            ChatMessage target = new ChatMessage(54, 1, "ed_ann", "ed_bao", "Đang gõ", "", true, false);
            input.startEdit(target);
            check("client: ChatInputPanel vào chế độ sửa", input.isEditing());
            input.cancelEditIfMatches(999);
            check("client: cancelEditIfMatches khác ID giữ nguyên", input.isEditing());
            input.cancelEditIfMatches(54);
            check("client: cancelEditIfMatches trùng ID thoát chế độ sửa", !input.isEditing());
        });
    }
}
