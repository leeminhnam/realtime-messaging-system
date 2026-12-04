import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import file_notification.handler.FileNotificationHandler;
import group_chat.dao.GroupDAO;
import group_chat.dao.GroupMessageDAO;
import group_chat.handler.GroupChatHandler;
import private_chat.dao.ConversationDAO;
import private_chat.dao.MessageDAO;
import private_chat.handler.PrivateChatHandler;
import private_chat.model.ChatMessage;
import private_chat.view.MessageListPanel;
import private_chat.view.MessageSearchPanel;
import testutil.TestSupport;
import testutil.TestSupport.Capture;

import javax.swing.*;
import java.io.PrintWriter;
import java.util.*;

import static testutil.TestSupport.*;

public class MessageSearchTest {
    public static void main(String[] args) throws Exception {
        TestSupport.initTempDb();
        run();
        System.exit(TestSupport.summary());
    }

    public static void run() throws Exception {
        section("MESSAGE SEARCH");
        registerUsers("sr_ann", "sr_bao", "sr_cuong", "sr_stranger");
        Map<String, PrintWriter> online = new HashMap<>();

        // --- Private chat: validation & no side-effects ---
        check("private search: chưa đăng nhập bị từ chối",
                failed(searchPrivate("sr_bao", "hello", 0, 0, null)));
        check("private search: thiếu targetUser bị từ chối",
                failed(searchPrivate("", "hello", 0, 0, "sr_ann")));
        check("private search: từ khóa rỗng bị từ chối",
                failed(searchPrivate("sr_bao", "   ", 0, 0, "sr_ann")));

        JsonObject noConvRes = searchPrivate("sr_stranger", "hello", 0, 0, "sr_ann");
        check("private search: chưa từng chat trả rỗng và không tự tạo hội thoại",
                isStatus(noConvRes, "SEARCH_PRIVATE_MESSAGES_RESPONSE", "SUCCESS")
                        && noConvRes.getAsJsonObject("data").get("conversationId").getAsInt() == 0
                        && noConvRes.getAsJsonObject("data").getAsJsonArray("messages").size() == 0
                        && ConversationDAO.findConversation("sr_ann", "sr_stranger") == null);

        int conv = ConversationDAO.getOrCreateConversation("sr_ann", "sr_bao").getId();
        int m1 = MessageDAO.saveMessage(conv, "sr_ann", "Học lập trình mạng buổi 1").getId();
        int m2 = MessageDAO.saveMessage(conv, "sr_ann", "Giảm giá 100% cho khóa học").getId();
        int m3 = MessageDAO.saveMessage(conv, "sr_bao", "LỊCH HỌC tuần này có đổi không?").getId();
        int m4 = MessageDAO.saveMessage(conv, "sr_ann", "Tin này sẽ bị thu hồi: học bài").getId();
        int m5 = MessageDAO.saveMessage(conv, "sr_ann", "Nội dung cũ chưa sửa").getId();
        MessageDAO.recallMessage(m4, "sr_ann");
        MessageDAO.editMessage(m5, "sr_ann", "Đã sửa thành lịch học mới");

        // Gửi file đính kèm (lưu JSON media trong content)
        int mediaPrivateId = sendFile(false, "sr_bao", 0, "bao_cao_tuan.pdf", "FILE", "Gửi bản nháp báo cáo", "sr_ann", online);

        int unreadBefore = MessageDAO.getUnreadCount(conv, "sr_bao");
        JsonObject vnRes = searchPrivate("sr_ann", "học", 0, 0, "sr_bao");
        int unreadAfter = MessageDAO.getUnreadCount(conv, "sr_bao");
        check("private search: không tự đánh dấu đã đọc tin chưa đọc",
                unreadBefore > 0 && unreadAfter == unreadBefore);

        List<Integer> vnIds = extractIds(vnRes);
        check("private search: khớp tiếng Việt không phân biệt hoa thường, bỏ tin thu hồi, khớp nội dung đã sửa, mới nhất trước",
                isStatus(vnRes, "SEARCH_PRIVATE_MESSAGES_RESPONSE", "SUCCESS")
                        && vnIds.equals(Arrays.asList(m5, m3, m2, m1)));

        JsonObject oldContentRes = searchPrivate("sr_bao", "chưa sửa", 0, 0, "sr_ann");
        check("private search: không khớp nội dung cũ sau khi đã chỉnh sửa",
                extractIds(oldContentRes).isEmpty());

        JsonObject editedRes = searchPrivate("sr_bao", "lịch học mới", 0, 0, "sr_ann");
        check("private search: kết quả giữ trạng thái isEdited",
                extractIds(editedRes).equals(Collections.singletonList(m5))
                        && editedRes.getAsJsonObject("data").getAsJsonArray("messages")
                        .get(0).getAsJsonObject().get("isEdited").getAsBoolean());

        JsonObject percentRes = searchPrivate("sr_bao", "100%", 0, 0, "sr_ann");
        check("private search: ký tự % không bị hiểu là wildcard SQL",
                extractIds(percentRes).equals(Collections.singletonList(m2)));

        JsonObject underscoreRes = searchPrivate("sr_bao", "_", 0, 0, "sr_ann");
        check("private search: ký tự _ khớp chính xác (chỉ tên file chứa _), không khớp mọi tin",
                extractIds(underscoreRes).equals(Collections.singletonList(mediaPrivateId)));

        check("private search: không khớp nhầm tên trường JSON của tin media (isMedia/fileId)",
                extractIds(searchPrivate("sr_bao", "isMedia", 0, 0, "sr_ann")).isEmpty()
                        && extractIds(searchPrivate("sr_bao", "fileId", 0, 0, "sr_ann")).isEmpty());

        check("private search: tìm được tin media theo tên file và caption",
                extractIds(searchPrivate("sr_bao", "bao_cao_tuan", 0, 0, "sr_ann")).equals(Collections.singletonList(mediaPrivateId))
                        && extractIds(searchPrivate("sr_bao", "bản nháp", 0, 0, "sr_ann")).equals(Collections.singletonList(mediaPrivateId)));

        // Phân trang private search (limit=2 trên 4 kết quả: m5, m3, m2, m1)
        JsonObject page1 = searchPrivate("sr_bao", "học", 0, 2, "sr_ann");
        List<Integer> p1Ids = extractIds(page1);
        check("private search: phân trang trang 1 đúng thứ tự và hasMore=true",
                p1Ids.equals(Arrays.asList(m5, m3))
                        && page1.getAsJsonObject("data").get("hasMore").getAsBoolean());

        JsonObject page2 = searchPrivate("sr_bao", "học", m3, 2, "sr_ann");
        List<Integer> p2Ids = extractIds(page2);
        check("private search: phân trang trang cuối đúng thứ tự và hasMore=false",
                p2Ids.equals(Arrays.asList(m2, m1))
                        && !page2.getAsJsonObject("data").get("hasMore").getAsBoolean());

        // --- Group chat search ---
        int groupId = GroupDAO.createGroup("Search Group", "sr_ann", Arrays.asList("sr_bao", "sr_cuong"));
        int g1 = GroupMessageDAO.saveMessage(groupId, "sr_ann", "Đồ án Lập trình mạng").getId();
        int g2 = GroupMessageDAO.saveMessage(groupId, "sr_bao", "Nhắc nộp ĐỒ ÁN trước thứ 6").getId();
        int g3 = GroupMessageDAO.saveMessage(groupId, "sr_cuong", "Đồ án sẽ thu hồi").getId();
        int g4 = GroupMessageDAO.saveMessage(groupId, "sr_ann", "Nội dung nhóm cũ").getId();
        GroupMessageDAO.recallMessage(g3, "sr_cuong");
        GroupMessageDAO.editMessage(g4, "sr_ann", "Cập nhật đồ án cuối kỳ");
        int mediaGroupId = sendFile(true, "", groupId, "slide_do_an.pptx", "FILE", "", "sr_ann", online);

        check("group search: chưa đăng nhập bị từ chối",
                failed(searchGroup(groupId, "đồ án", 0, 0, null)));
        check("group search: người ngoài nhóm bị từ chối",
                failed(searchGroup(groupId, "đồ án", 0, 0, "sr_stranger")));
        check("group search: từ khóa rỗng bị từ chối",
                failed(searchGroup(groupId, "   ", 0, 0, "sr_ann")));
        check("group search: groupId sai kiểu bị từ chối",
                failed(invalidGroupSearch("{\"groupId\":\"abc\",\"keyword\":\"test\"}")));

        JsonObject gRes = searchGroup(groupId, "đồ án", 0, 0, "sr_bao");
        List<Integer> gIds = extractIds(gRes);
        check("group search: khớp tiếng Việt hoa thường, bỏ tin thu hồi, khớp tin đã sửa",
                isStatus(gRes, "SEARCH_GROUP_MESSAGES_RESPONSE", "SUCCESS")
                        && gIds.equals(Arrays.asList(g4, g2, g1)));

        JsonObject firstGroupMsg = gRes.getAsJsonObject("data").getAsJsonArray("messages").get(0).getAsJsonObject();
        check("group search: kết quả kèm senderFullName và isEdited",
                firstGroupMsg.has("senderFullName")
                        && !firstGroupMsg.get("senderFullName").getAsString().isEmpty()
                        && firstGroupMsg.get("isEdited").getAsBoolean());

        check("group search: không khớp trường JSON media, nhưng khớp tên file nhóm",
                extractIds(searchGroup(groupId, "isMedia", 0, 0, "sr_ann")).isEmpty()
                        && extractIds(searchGroup(groupId, "slide_do_an", 0, 0, "sr_ann")).equals(Collections.singletonList(mediaGroupId)));

        JsonObject gPage1 = searchGroup(groupId, "đồ án", 0, 2, "sr_ann");
        JsonObject gPage2 = searchGroup(groupId, "đồ án", g2, 2, "sr_ann");
        check("group search: phân trang chính xác",
                extractIds(gPage1).equals(Arrays.asList(g4, g2))
                        && gPage1.getAsJsonObject("data").get("hasMore").getAsBoolean()
                        && extractIds(gPage2).equals(Collections.singletonList(g1))
                        && !gPage2.getAsJsonObject("data").get("hasMore").getAsBoolean());

        GroupDAO.removeMember(groupId, "sr_cuong");
        check("group search: thành viên đã rời nhóm không được tìm kiếm",
                failed(searchGroup(groupId, "đồ án", 0, 0, "sr_cuong")));

        testClient();
    }

    private static JsonObject searchPrivate(String targetUser, String keyword, int beforeId, int limit, String username) {
        Capture out = new Capture();
        JsonObject data = new JsonObject();
        if (targetUser != null) data.addProperty("targetUser", targetUser);
        if (keyword != null) data.addProperty("keyword", keyword);
        if (beforeId > 0) data.addProperty("beforeId", beforeId);
        if (limit > 0) data.addProperty("limit", limit);
        JsonObject req = new JsonObject();
        req.addProperty("action", "SEARCH_PRIVATE_MESSAGES");
        req.add("data", data);
        PrivateChatHandler.handlePrivateChatAction(req, out.writer, username, new HashMap<>());
        return out.last();
    }

    private static JsonObject searchGroup(int groupId, String keyword, int beforeId, int limit, String username) {
        Capture out = new Capture();
        JsonObject data = new JsonObject();
        data.addProperty("groupId", groupId);
        if (keyword != null) data.addProperty("keyword", keyword);
        if (beforeId > 0) data.addProperty("beforeId", beforeId);
        if (limit > 0) data.addProperty("limit", limit);
        JsonObject req = new JsonObject();
        req.addProperty("action", "SEARCH_GROUP_MESSAGES");
        req.add("data", data);
        GroupChatHandler.handleGroupChatAction(req, out.writer, username, new HashMap<>());
        return out.last();
    }

    private static JsonObject invalidGroupSearch(String dataJson) {
        Capture out = new Capture();
        GroupChatHandler.handleGroupChatAction(request("SEARCH_GROUP_MESSAGES", dataJson), out.writer, "sr_ann", new HashMap<>());
        return out.last();
    }

    private static int sendFile(boolean group, String receiver, int groupId, String fileName, String fileType,
            String caption, String sender, Map<String, PrintWriter> online) {
        JsonObject data = new JsonObject();
        if (group) data.addProperty("groupId", groupId);
        else data.addProperty("receiver", receiver);
        data.addProperty("fileName", fileName);
        data.addProperty("fileType", fileType);
        data.addProperty("caption", caption);
        data.addProperty("base64Data", Base64.getEncoder().encodeToString(new byte[]{1, 2, 3, 4}));
        JsonObject req = new JsonObject();
        req.addProperty("action", group ? "SEND_GROUP_FILE" : "SEND_FILE");
        req.add("data", data);
        Capture out = new Capture();
        FileNotificationHandler.handleFileNotificationAction(req, out.writer, sender, online);
        return out.last().getAsJsonObject("data").get("id").getAsInt();
    }

    private static List<Integer> extractIds(JsonObject response) {
        List<Integer> ids = new ArrayList<>();
        if (response == null || !response.has("data") || !response.get("data").isJsonObject()) return ids;
        JsonArray arr = response.getAsJsonObject("data").getAsJsonArray("messages");
        if (arr == null) return ids;
        for (int i = 0; i < arr.size(); i++) {
            ids.add(arr.get(i).getAsJsonObject().get("id").getAsInt());
        }
        return ids;
    }

    private static boolean failed(JsonObject response) {
        return response != null && "FAILED".equals(response.get("status").getAsString());
    }

    private static void testClient() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MessageSearchPanel searchPanel = new MessageSearchPanel();
            List<String> triggered = new ArrayList<>();
            searchPanel.setSearchListener((kw, before) -> triggered.add(kw + ":" + before));

            searchPanel.triggerSearch("học");
            check("client search: triggerSearch mở panel và phát sự kiện tìm kiếm",
                    searchPanel.isVisible() && triggered.equals(Collections.singletonList("học:0")));

            ChatMessage msg1 = new ChatMessage(101, 1, "sr_ann", "sr_bao", "Học lập trình", "2026-12-04 10:00:00", true, true);
            ChatMessage msg2 = new ChatMessage(102, 1, "sr_bao", "sr_ann", "Lịch học mới", "2026-12-04 10:05:00", false, true);
            searchPanel.setResults("học", Arrays.asList(msg2, msg1), 0, false);
            check("client search: nạp đúng danh sách kết quả", searchPanel.getResultCount() == 2);

            searchPanel.setResults("khác", Collections.singletonList(msg1), 0, false);
            check("client search: bỏ qua kết quả cũ không khớp từ khóa hiện tại", searchPanel.getResultCount() == 2);

            searchPanel.removeMessage(101);
            check("client search: tự xóa tin đã thu hồi khỏi kết quả tìm kiếm", searchPanel.getResultCount() == 1);

            searchPanel.updateMessage(102, "Nội dung không còn khớp");
            check("client search: tự loại tin đã sửa nếu không còn khớp từ khóa", searchPanel.getResultCount() == 0);

            searchPanel.reset();
            check("client search: reset đóng panel và xóa trạng thái",
                    !searchPanel.isVisible() && searchPanel.getActiveKeyword().isEmpty());

            MessageListPanel listPanel = new MessageListPanel();
            listPanel.setMessages(Arrays.asList(msg1, msg2), true);
            check("client list: scrollToMessage trả true với tin đã nạp và false với tin chưa nạp",
                    listPanel.scrollToMessage(101) && !listPanel.scrollToMessage(999) && listPanel.hasMoreMessages());
        });
    }
}
