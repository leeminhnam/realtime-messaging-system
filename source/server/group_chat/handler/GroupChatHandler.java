package group_chat.handler;

import account.dao.UserDAO;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import file_notification.dao.FileAttachmentDAO;
import group_chat.dao.GroupDAO;
import group_chat.dao.GroupMessageDAO;
import group_chat.model.ChatGroup;
import group_chat.model.GroupMember;
import group_chat.model.GroupMessage;
import private_chat.handler.PrivateChatHandler;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GroupChatHandler {
    private static final Gson gson = new Gson();

    // Giới hạn đầu vào để Client không làm Server quá tải
    public static final int MAX_MESSAGE_LENGTH = 2000;
    public static final int DEFAULT_HISTORY_LIMIT = 50;
    public static final int MAX_HISTORY_LIMIT = 100;

    // Các action của chat nhóm
    public static boolean isGroupChatAction(String action) {
        return "CREATE_GROUP".equalsIgnoreCase(action)
                || "GET_MY_GROUPS".equalsIgnoreCase(action)
                || "GET_GROUP_MEMBERS".equalsIgnoreCase(action)
                || "ADD_GROUP_MEMBER".equalsIgnoreCase(action)
                || "REMOVE_GROUP_MEMBER".equalsIgnoreCase(action)
                || "TRANSFER_LEADER".equalsIgnoreCase(action)
                || "LEAVE_GROUP".equalsIgnoreCase(action)
                || "DELETE_GROUP".equalsIgnoreCase(action)
                || "SEND_GROUP_MESSAGE".equalsIgnoreCase(action)
                || "GET_GROUP_HISTORY".equalsIgnoreCase(action)
                || "SEARCH_GROUP_MESSAGES".equalsIgnoreCase(action)
                || "RECALL_GROUP_MESSAGE".equalsIgnoreCase(action)
                || "EDIT_GROUP_MESSAGE".equalsIgnoreCase(action);
    }

    public static void handleGroupChatAction(JsonObject req, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {

        if (currentUsername == null || currentUsername.trim().isEmpty()) {
            sendResponse(writer, "ERROR", "FAILED", "Bạn cần đăng nhập để dùng chat nhóm!", null);
            return;
        }

        String action = req.has("action") ? req.get("action").getAsString() : "";
        JsonObject data = req.has("data") && !req.get("data").isJsonNull() ? req.getAsJsonObject("data")
                : new JsonObject();

        switch (action) {
            case "CREATE_GROUP":
                handleCreateGroup(data, writer, currentUsername, onlineClients);
                break;
            case "GET_MY_GROUPS":
                handleGetMyGroups(writer, currentUsername);
                break;
            case "GET_GROUP_MEMBERS":
                handleGetMembers(data, writer, currentUsername);
                break;
            case "ADD_GROUP_MEMBER":
                handleAddMember(data, writer, currentUsername, onlineClients);
                break;
            case "REMOVE_GROUP_MEMBER":
                handleRemoveMember(data, writer, currentUsername, onlineClients);
                break;
            case "TRANSFER_LEADER":
                handleTransferLeader(data, writer, currentUsername, onlineClients);
                break;
            case "LEAVE_GROUP":
                handleLeaveGroup(data, writer, currentUsername, onlineClients);
                break;
            case "DELETE_GROUP":
                handleDeleteGroup(data, writer, currentUsername, onlineClients);
                break;
            case "SEND_GROUP_MESSAGE":
                handleSendMessage(data, writer, currentUsername, onlineClients);
                break;
            case "RECALL_GROUP_MESSAGE":
                handleRecallMessage(data, writer, currentUsername, onlineClients);
                break;
            case "EDIT_GROUP_MESSAGE":
                handleEditMessage(data, writer, currentUsername, onlineClients);
                break;
            case "GET_GROUP_HISTORY":
                handleGetHistory(data, writer, currentUsername);
                break;
            case "SEARCH_GROUP_MESSAGES":
                handleSearchMessages(data, writer, currentUsername);
                break;
            default:
                sendResponse(writer, "ERROR", "FAILED", "Hành động chat nhóm không hợp lệ!", null);
                break;
        }
    }

    // Tạo nhóm mới
    private static void handleCreateGroup(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {

        String name = data.has("name") ? data.get("name").getAsString().trim() : "";
        if (name.isEmpty() || name.length() > 50) {
            sendResponse(writer, "CREATE_GROUP_RESPONSE", "FAILED", "Tên nhóm phải từ 1 đến 50 ký tự!", null);
            return;
        }

        List<String> members = new ArrayList<>();
        if (data.has("members")) {
            for (JsonElement elem : data.getAsJsonArray("members")) {
                String username = elem.getAsString().trim();
                if (!username.equalsIgnoreCase(currentUsername)
                        && !containsIgnoreCase(members, username)
                        && UserDAO.getUserByUsername(username) != null) {
                    members.add(username);
                }
            }
        }
        if (members.size() < 2) {
            sendResponse(writer, "CREATE_GROUP_RESPONSE", "FAILED", "Nhóm cần tối thiểu 3 người, hãy chọn ít nhất 2 thành viên!", null);
            return;
        }

        int groupId = GroupDAO.createGroup(name, currentUsername, members);
        if (groupId < 0) {
            sendResponse(writer, "CREATE_GROUP_RESPONSE", "FAILED", "Không thể tạo nhóm!", null);
            return;
        }

        JsonObject resData = new JsonObject();
        resData.addProperty("groupId", groupId);
        sendResponse(writer, "CREATE_GROUP_RESPONSE", "SUCCESS", "Tạo nhóm thành công!", resData);

        System.out.println("[GROUP] @" + currentUsername + " tạo nhóm '" + name + "' (id=" + groupId + ")");
        notifyGroupUpdated(groupId, getMemberUsernames(groupId), onlineClients);
    }

    // Các nhóm mà người dùng đang tham gia
    private static void handleGetMyGroups(PrintWriter writer, String currentUsername) {
        List<ChatGroup> groups = GroupDAO.getGroupsOfUser(currentUsername);

        JsonArray arr = new JsonArray();
        for (ChatGroup g : groups) {
            JsonObject obj = new JsonObject();
            obj.addProperty("id", g.getId());
            obj.addProperty("name", g.getName());
            obj.addProperty("leader", g.getLeaderUsername());
            obj.addProperty("memberCount", g.getMemberCount());
            arr.add(obj);
        }

        JsonObject resData = new JsonObject();
        resData.add("groups", arr);
        sendResponse(writer, "GET_MY_GROUPS_RESPONSE", "SUCCESS", "Tải danh sách nhóm thành công!", resData);
    }

    private static void handleGetMembers(JsonObject data, PrintWriter writer, String currentUsername) {
        int groupId = data.has("groupId") ? data.get("groupId").getAsInt() : 0;
        if (GroupDAO.getRole(groupId, currentUsername) == null) {
            sendResponse(writer, "GET_GROUP_MEMBERS_RESPONSE", "FAILED", "Bạn không thuộc nhóm này!", null);
            return;
        }

        JsonObject resData = new JsonObject();
        resData.addProperty("groupId", groupId);
        resData.add("members", gson.toJsonTree(GroupDAO.getMembers(groupId)));
        sendResponse(writer, "GET_GROUP_MEMBERS_RESPONSE", "SUCCESS", "Tải thành viên thành công!", resData);
    }

    private static void handleAddMember(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {

        int groupId = data.has("groupId") ? data.get("groupId").getAsInt() : 0;
        String target = data.has("username") ? data.get("username").getAsString().trim() : "";

        if (!isLeader(groupId, currentUsername)) {
            sendResponse(writer, "ADD_GROUP_MEMBER_RESPONSE", "FAILED", "Chỉ trưởng nhóm mới được thêm thành viên!", null);
            return;
        }
        if (target.isEmpty() || UserDAO.getUserByUsername(target) == null) {
            sendResponse(writer, "ADD_GROUP_MEMBER_RESPONSE", "FAILED", "Người dùng không tồn tại!", null);
            return;
        }
        if (GroupDAO.getRole(groupId, target) != null) {
            sendResponse(writer, "ADD_GROUP_MEMBER_RESPONSE", "FAILED", "Người này đã ở trong nhóm!", null);
            return;
        }
        if (!GroupDAO.addMember(groupId, target, GroupDAO.MEMBER)) {
            sendResponse(writer, "ADD_GROUP_MEMBER_RESPONSE", "FAILED", "Không thể thêm thành viên!", null);
            return;
        }

        sendResponse(writer, "ADD_GROUP_MEMBER_RESPONSE", "SUCCESS", "Đã thêm @" + target + " vào nhóm!", null);
        notifyGroupUpdated(groupId, getMemberUsernames(groupId), onlineClients);
    }

    private static void handleRemoveMember(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {

        int groupId = data.has("groupId") ? data.get("groupId").getAsInt() : 0;
        String target = data.has("username") ? data.get("username").getAsString().trim() : "";

        if (!isLeader(groupId, currentUsername)) {
            sendResponse(writer, "REMOVE_GROUP_MEMBER_RESPONSE", "FAILED", "Chỉ trưởng nhóm mới được xóa thành viên!", null);
            return;
        }
        if (target.equalsIgnoreCase(currentUsername)) {
            sendResponse(writer, "REMOVE_GROUP_MEMBER_RESPONSE", "FAILED", "Không thể tự xóa mình, hãy dùng chức năng Rời nhóm!", null);
            return;
        }
        if (GroupDAO.getRole(groupId, target) == null) {
            sendResponse(writer, "REMOVE_GROUP_MEMBER_RESPONSE", "FAILED", "Người này không ở trong nhóm!", null);
            return;
        }

        List<String> toNotify = getMemberUsernames(groupId);
        GroupDAO.removeMember(groupId, target);

        sendResponse(writer, "REMOVE_GROUP_MEMBER_RESPONSE", "SUCCESS", "Đã xóa @" + target + " khỏi nhóm!", null);
        notifyGroupUpdated(groupId, toNotify, onlineClients);
    }

    // Chuyển quyền trưởng nhóm
    private static void handleTransferLeader(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {

        int groupId = data.has("groupId") ? data.get("groupId").getAsInt() : 0;
        String target = data.has("username") ? data.get("username").getAsString().trim() : "";

        if (!isLeader(groupId, currentUsername)) {
            sendResponse(writer, "TRANSFER_LEADER_RESPONSE", "FAILED", "Chỉ trưởng nhóm mới được chuyển quyền!", null);
            return;
        }
        if (target.equalsIgnoreCase(currentUsername) || GroupDAO.getRole(groupId, target) == null) {
            sendResponse(writer, "TRANSFER_LEADER_RESPONSE", "FAILED", "Hãy chọn một thành viên khác trong nhóm!", null);
            return;
        }

        if (!GroupDAO.transferLeader(groupId, currentUsername, target)) {
            sendResponse(writer, "TRANSFER_LEADER_RESPONSE", "FAILED", "Không thể chuyển quyền trưởng nhóm, vui lòng thử lại!", null);
            return;
        }

        sendResponse(writer, "TRANSFER_LEADER_RESPONSE", "SUCCESS", "Đã chuyển quyền trưởng nhóm cho @" + target + "!", null);
        notifyGroupUpdated(groupId, getMemberUsernames(groupId), onlineClients);
    }

    // Rời nhóm
    private static void handleLeaveGroup(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {

        int groupId = data.has("groupId") ? data.get("groupId").getAsInt() : 0;
        String role = GroupDAO.getRole(groupId, currentUsername);
        if (role == null) {
            sendResponse(writer, "LEAVE_GROUP_RESPONSE", "FAILED", "Bạn không thuộc nhóm này!", null);
            return;
        }

        List<String> toNotify = getMemberUsernames(groupId);

        if (GroupDAO.LEADER.equals(role)) {
            if (toNotify.size() > 1) {
                sendResponse(writer, "LEAVE_GROUP_RESPONSE", "FAILED", "Trưởng nhóm cần chuyển quyền cho người khác trước khi rời nhóm!", null);
                return;
            }
            if (!GroupDAO.deleteGroup(groupId)) {
                sendResponse(writer, "LEAVE_GROUP_RESPONSE", "FAILED", "Không thể rời nhóm, vui lòng thử lại!", null);
                return;
            }
        } else {
            GroupDAO.removeMember(groupId, currentUsername);
        }

        sendResponse(writer, "LEAVE_GROUP_RESPONSE", "SUCCESS", "Bạn đã rời nhóm!", null);
        notifyGroupUpdated(groupId, toNotify, onlineClients);
    }

    // Chỉ trưởng nhóm được xóa nhóm
    private static void handleDeleteGroup(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {

        int groupId = data.has("groupId") ? data.get("groupId").getAsInt() : 0;
        if (!isLeader(groupId, currentUsername)) {
            sendResponse(writer, "DELETE_GROUP_RESPONSE", "FAILED", "Chỉ trưởng nhóm mới được xóa nhóm!", null);
            return;
        }

        ChatGroup group = GroupDAO.getGroupById(groupId);
        String groupName = group != null ? group.getName() : "";
        List<String> toNotify = getMemberUsernames(groupId);
        if (!GroupDAO.deleteGroup(groupId)) {
            sendResponse(writer, "DELETE_GROUP_RESPONSE", "FAILED", "Không thể xóa nhóm, vui lòng thử lại!", null);
            return;
        }

        JsonObject resData = new JsonObject();
        resData.addProperty("groupId", groupId);
        sendResponse(writer, "DELETE_GROUP_RESPONSE", "SUCCESS", "Đã xóa nhóm \"" + groupName + "\"!", resData);

        System.out.println("[GROUP] @" + currentUsername + " xóa nhóm '" + groupName + "' (id=" + groupId + ")");
        notifyGroupDeleted(groupId, groupName, currentUsername, toNotify, onlineClients);
    }

    // Lưu tin trước, phản hồi người gửi rồi mới chuyển cho các thành viên đang online
    private static void handleSendMessage(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {

        int groupId = data.has("groupId") ? data.get("groupId").getAsInt() : 0;
        String content = data.has("content") ? data.get("content").getAsString().trim() : "";

        if (GroupDAO.getRole(groupId, currentUsername) == null) {
            sendResponse(writer, "SEND_GROUP_MESSAGE_RESPONSE", "FAILED", "Bạn không thuộc nhóm này!", null);
            return;
        }
        if (content.isEmpty()) {
            sendResponse(writer, "SEND_GROUP_MESSAGE_RESPONSE", "FAILED", "Nội dung tin nhắn không được để trống!", null);
            return;
        }
        if (content.length() > MAX_MESSAGE_LENGTH) {
            sendResponse(writer, "SEND_GROUP_MESSAGE_RESPONSE", "FAILED",
                    "Tin nhắn tối đa " + MAX_MESSAGE_LENGTH + " ký tự!", null);
            return;
        }

        Integer replyToMessageId = PrivateChatHandler.parseOptionalReplyId(data);
        if (replyToMessageId != null && replyToMessageId < 0) {
            sendResponse(writer, "SEND_GROUP_MESSAGE_RESPONSE", "FAILED", "ID tin nhắn trả lời không hợp lệ!", null);
            return;
        }
        if (replyToMessageId != null) {
            String replyError = validateGroupReply(groupId, replyToMessageId);
            if (replyError != null) {
                sendResponse(writer, "SEND_GROUP_MESSAGE_RESPONSE", "FAILED", replyError, null);
                return;
            }
        }

        GroupMessage saved = GroupMessageDAO.saveMessageIfMember(groupId, currentUsername, content, replyToMessageId);
        if (saved == null) {
            String reason = GroupDAO.getRole(groupId, currentUsername) == null
                    ? "Bạn không thuộc nhóm này!" : "Lỗi lưu tin nhắn vào CSDL!";
            sendResponse(writer, "SEND_GROUP_MESSAGE_RESPONSE", "FAILED", reason, null);
            return;
        }

        JsonObject msgData = messageToJson(saved);
        sendResponse(writer, "SEND_GROUP_MESSAGE_RESPONSE", "SUCCESS", "Gửi tin nhắn nhóm thành công!", msgData);
        forwardToMembers(saved.getGroupId(), currentUsername, msgData, onlineClients);
    }

    // Đẩy RECEIVE_GROUP_MESSAGE tới các thành viên online
    public static void forwardToMembers(int groupId, String senderUsername, JsonObject msgData,
            Map<String, PrintWriter> onlineClients) {
        JsonObject receivePacket = new JsonObject();
        receivePacket.addProperty("action", "RECEIVE_GROUP_MESSAGE");
        receivePacket.addProperty("status", "SUCCESS");
        receivePacket.add("data", msgData);
        String packet = gson.toJson(receivePacket);

        for (String member : getMemberUsernames(groupId)) {
            if (!member.equalsIgnoreCase(senderUsername)) {
                PrintWriter memberWriter = findWriter(onlineClients, member);
                if (memberWriter != null) {
                    memberWriter.println(packet);
                }
            }
        }
    }

    private static void handleRecallMessage(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {
        final String response = "RECALL_GROUP_MESSAGE_RESPONSE";
        int messageId;
        try {
            messageId = data.has("messageId") ? data.get("messageId").getAsInt() : 0;
        } catch (RuntimeException e) {
            messageId = 0;
        }
        GroupMessage message = messageId > 0 ? GroupMessageDAO.getMessageById(messageId) : null;
        if (message == null || !message.getSenderUsername().equalsIgnoreCase(currentUsername)
                || GroupDAO.getRole(message.getGroupId(), currentUsername) == null) {
            sendResponse(writer, response, "FAILED", "Không thể thu hồi tin nhắn này!", null);
            return;
        }
        int fileId = FileAttachmentDAO.getFileIdByMessage(messageId, 0, message.getGroupId());
        if (!GroupMessageDAO.recallMessage(messageId, currentUsername)) {
            sendResponse(writer, response, "FAILED", "Tin nhắn đã được thu hồi hoặc không thể cập nhật!", null);
            return;
        }
        JsonObject result = new JsonObject();
        result.addProperty("messageId", messageId);
        result.addProperty("groupId", message.getGroupId());
        if (fileId > 0) result.addProperty("fileId", fileId);
        sendResponse(writer, response, "SUCCESS", "Đã thu hồi tin nhắn!", result);
        for (String member : getMemberUsernames(message.getGroupId())) {
            if (!member.equalsIgnoreCase(currentUsername)) {
                PrintWriter memberWriter = findWriter(onlineClients, member);
                if (memberWriter != null) {
                    sendResponse(memberWriter, "GROUP_MESSAGE_RECALLED", "SUCCESS", "Đã thu hồi tin nhắn!", result);
                }
            }
        }
    }

    private static void handleEditMessage(JsonObject data, PrintWriter writer, String currentUsername,
            Map<String, PrintWriter> onlineClients) {
        final String response = "EDIT_GROUP_MESSAGE_RESPONSE";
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
        if (content.length() > MAX_MESSAGE_LENGTH) {
            sendResponse(writer, response, "FAILED",
                    "Tin nhắn tối đa " + MAX_MESSAGE_LENGTH + " ký tự!", null);
            return;
        }
        GroupMessage message = messageId > 0 ? GroupMessageDAO.getMessageById(messageId) : null;
        if (message == null || !message.getSenderUsername().equalsIgnoreCase(currentUsername)
                || GroupDAO.getRole(message.getGroupId(), currentUsername) == null) {
            sendResponse(writer, response, "FAILED", "Không thể sửa tin nhắn này!", null);
            return;
        }
        if (message.isRecalled()) {
            sendResponse(writer, response, "FAILED", "Không thể sửa tin nhắn đã thu hồi!", null);
            return;
        }
        if (FileAttachmentDAO.getFileIdByMessage(messageId, 0, message.getGroupId()) > 0) {
            sendResponse(writer, response, "FAILED", "Chỉ có thể sửa tin nhắn văn bản!", null);
            return;
        }
        if (content.equals(message.getContent())) {
            sendResponse(writer, response, "FAILED", "Nội dung tin nhắn chưa thay đổi!", null);
            return;
        }
        if (!GroupMessageDAO.editMessage(messageId, currentUsername, content)) {
            sendResponse(writer, response, "FAILED", "Không thể cập nhật tin nhắn!", null);
            return;
        }
        JsonObject result = new JsonObject();
        result.addProperty("messageId", messageId);
        result.addProperty("groupId", message.getGroupId());
        result.addProperty("content", content);
        result.addProperty("isEdited", true);
        sendResponse(writer, response, "SUCCESS", "Đã chỉnh sửa tin nhắn!", result);
        for (String member : getMemberUsernames(message.getGroupId())) {
            if (!member.equalsIgnoreCase(currentUsername)) {
                PrintWriter memberWriter = findWriter(onlineClients, member);
                if (memberWriter != null) {
                    sendResponse(memberWriter, "GROUP_MESSAGE_EDITED", "SUCCESS", "Đã chỉnh sửa tin nhắn!", result);
                }
            }
        }
    }

    // Lịch sử nhóm, có beforeId thì lấy trang tin cũ hơn tin đó
    private static void handleGetHistory(JsonObject data, PrintWriter writer, String currentUsername) {
        int groupId = data.has("groupId") ? data.get("groupId").getAsInt() : 0;
        int beforeId = data.has("beforeId") ? data.get("beforeId").getAsInt() : 0;
        int limit = readHistoryLimit(data);

        if (GroupDAO.getRole(groupId, currentUsername) == null) {
            sendResponse(writer, "GET_GROUP_HISTORY_RESPONSE", "FAILED", "Bạn không thuộc nhóm này!", null);
            return;
        }

        List<GroupMessage> history = GroupMessageDAO.getHistory(groupId, beforeId, limit);
        JsonArray arr = new JsonArray();
        for (GroupMessage m : history) {
            arr.add(messageToJson(m));
        }

        JsonObject resData = new JsonObject();
        resData.addProperty("groupId", groupId);
        resData.addProperty("beforeId", beforeId);
        resData.addProperty("hasMore", history.size() == limit);
        resData.add("messages", arr);
        sendResponse(writer, "GET_GROUP_HISTORY_RESPONSE", "SUCCESS", "Tải lịch sử nhóm thành công!", resData);
    }

    // Tìm kiếm tin nhắn trong nhóm
    private static void handleSearchMessages(JsonObject data, PrintWriter writer, String currentUsername) {
        final String response = "SEARCH_GROUP_MESSAGES_RESPONSE";
        int groupId = readOptionalInt(data, "groupId", 0);
        if (GroupDAO.getRole(groupId, currentUsername) == null) {
            sendResponse(writer, response, "FAILED", "Bạn không thuộc nhóm này!", null);
            return;
        }

        String keyword = readStringField(data, "keyword");
        if (keyword.isEmpty()) {
            sendResponse(writer, response, "FAILED", "Từ khóa tìm kiếm không được để trống!", null);
            return;
        }

        int beforeId = readOptionalInt(data, "beforeId", 0);
        int limit = readHistoryLimit(data);

        List<GroupMessage> matches = GroupMessageDAO.searchMessages(groupId, keyword, beforeId, limit + 1);
        boolean hasMore = matches.size() > limit;
        if (hasMore) {
            matches = matches.subList(0, limit);
        }

        JsonArray arr = new JsonArray();
        for (GroupMessage m : matches) {
            arr.add(messageToJson(m));
        }

        JsonObject resData = new JsonObject();
        resData.addProperty("groupId", groupId);
        resData.addProperty("keyword", keyword);
        resData.addProperty("beforeId", beforeId);
        resData.addProperty("hasMore", hasMore);
        resData.add("messages", arr);
        sendResponse(writer, response, "SUCCESS", "Tìm kiếm tin nhắn nhóm thành công!", resData);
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

    // Báo GROUP_UPDATED để Client tự tải lại danh sách nhóm
    private static void notifyGroupUpdated(int groupId, List<String> usernames, Map<String, PrintWriter> onlineClients) {
        JsonObject packet = new JsonObject();
        packet.addProperty("action", "GROUP_UPDATED");
        packet.addProperty("status", "SUCCESS");
        JsonObject data = new JsonObject();
        data.addProperty("groupId", groupId);
        packet.add("data", data);
        String json = gson.toJson(packet);

        for (String username : usernames) {
            PrintWriter w = findWriter(onlineClients, username);
            if (w != null) {
                w.println(json);
            }
        }
    }

    // Báo GROUP_DELETED để Client đóng khung chat nhóm đó và tải lại danh sách nhóm
    private static void notifyGroupDeleted(int groupId, String groupName, String deletedBy, List<String> usernames,
            Map<String, PrintWriter> onlineClients) {
        JsonObject packet = new JsonObject();
        packet.addProperty("action", "GROUP_DELETED");
        packet.addProperty("status", "SUCCESS");
        JsonObject data = new JsonObject();
        data.addProperty("groupId", groupId);
        data.addProperty("groupName", groupName);
        data.addProperty("deletedBy", deletedBy);
        packet.add("data", data);
        String json = gson.toJson(packet);

        for (String username : usernames) {
            PrintWriter w = findWriter(onlineClients, username);
            if (w != null) {
                w.println(json);
            }
        }
    }

    private static boolean isLeader(int groupId, String username) {
        return GroupDAO.LEADER.equals(GroupDAO.getRole(groupId, username));
    }

    private static List<String> getMemberUsernames(int groupId) {
        List<String> names = new ArrayList<>();
        for (GroupMember m : GroupDAO.getMembers(groupId)) {
            names.add(m.getUsername());
        }
        return names;
    }

    // Tìm theo username
    private static PrintWriter findWriter(Map<String, PrintWriter> onlineClients, String username) {
        for (Map.Entry<String, PrintWriter> entry : onlineClients.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(username)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static boolean containsIgnoreCase(List<String> list, String value) {
        for (String s : list) {
            if (s.equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }

    public static String validateGroupReply(int groupId, int replyToMessageId) {
        GroupMessage target = GroupMessageDAO.getMessageById(replyToMessageId);
        if (target == null || target.getGroupId() != groupId) {
            return "Không tìm thấy tin nhắn cần trả lời trong nhóm này!";
        }
        if (target.isRecalled()) {
            return "Không thể trả lời tin nhắn đã thu hồi!";
        }
        return null;
    }

    // Đổi GroupMessage thành JSON gửi về Client
    public static JsonObject messageToJson(GroupMessage m) {
        JsonObject obj = new JsonObject();
        obj.addProperty("id", m.getId());
        obj.addProperty("groupId", m.getGroupId());
        obj.addProperty("sender", m.getSenderUsername());
        obj.addProperty("senderFullName", m.getSenderFullName());
        obj.addProperty("content", m.getContent());
        obj.addProperty("sentAt", m.getSentAt());
        obj.addProperty("isRecalled", m.isRecalled());
        obj.addProperty("isEdited", m.isEdited());
        if (m.getReplyToMessageId() != null) {
            obj.addProperty("replyToMessageId", m.getReplyToMessageId());
            if (m.getReplyToSender() != null) {
                obj.addProperty("replyToSender", m.getReplyToSender());
            }
            if (m.getReplyToSenderFullName() != null) {
                obj.addProperty("replyToSenderFullName", m.getReplyToSenderFullName());
            }
            if (m.getReplyToContent() != null) {
                obj.addProperty("replyToContent", m.getReplyToContent());
            }
            if (m.getReplyToRecalled() != null) {
                obj.addProperty("replyToRecalled", m.getReplyToRecalled());
            }
        }
        return obj;
    }

    private static void sendResponse(PrintWriter writer, String action, String status, String message, JsonObject data) {
        PrivateChatHandler.sendResponse(writer, action, status, message, data);
    }
}
