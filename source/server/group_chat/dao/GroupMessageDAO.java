package group_chat.dao;

import database.DatabaseManager;
import group_chat.model.GroupMessage;
import util.MessageSearchUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class GroupMessageDAO {
    // Câu SELECT dùng chung
    private static final String SELECT_MESSAGE = "SELECT m.id, m.group_id, m.sender_username, u.full_name, "
            + "m.content, m.sent_at, m.is_recalled, m.is_edited, m.reply_to_message_id, "
            + "r.sender_username AS reply_sender_username, ru.full_name AS reply_sender_full_name, "
            + "r.content AS reply_content, r.is_recalled AS reply_is_recalled "
            + "FROM group_messages m "
            + "LEFT JOIN users u ON u.username = m.sender_username "
            + "LEFT JOIN group_messages r ON r.id = m.reply_to_message_id "
            + "LEFT JOIN users ru ON ru.username = r.sender_username ";

    public static GroupMessage saveMessage(int groupId, String senderUsername, String content) {
        return saveMessage(groupId, senderUsername, content, null);
    }

    public static GroupMessage saveMessage(int groupId, String senderUsername, String content, Integer replyToMessageId) {
        String sql = "INSERT INTO group_messages(group_id, sender_username, content, sent_at, reply_to_message_id) "
                + "VALUES(?, ?, ?, datetime('now', 'localtime'), ?)";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setInt(1, groupId);
            pstmt.setString(2, senderUsername);
            pstmt.setString(3, content);
            if (replyToMessageId != null && replyToMessageId > 0) {
                pstmt.setInt(4, replyToMessageId);
            } else {
                pstmt.setNull(4, Types.INTEGER);
            }
            pstmt.executeUpdate();

            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    return getMessageById(rs.getInt(1));
                }
            }
        } catch (SQLException e) {
            System.err.println("[GroupMessageDAO] Lỗi lưu tin nhắn nhóm: " + e.getMessage());
        }
        return null;
    }

    public static GroupMessage saveMessageIfMember(int groupId, String senderUsername, String content) {
        return saveMessageIfMember(groupId, senderUsername, content, null);
    }

    public static GroupMessage saveMessageIfMember(int groupId, String senderUsername, String content, Integer replyToMessageId) {
        String sql = "INSERT INTO group_messages(group_id, sender_username, content, sent_at, reply_to_message_id) "
                + "SELECT ?, ?, ?, datetime('now', 'localtime'), ? "
                + "WHERE EXISTS (SELECT 1 FROM group_members WHERE group_id = ? AND username = ?)";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setInt(1, groupId);
            pstmt.setString(2, senderUsername);
            pstmt.setString(3, content);
            if (replyToMessageId != null && replyToMessageId > 0) {
                pstmt.setInt(4, replyToMessageId);
            } else {
                pstmt.setNull(4, Types.INTEGER);
            }
            pstmt.setInt(5, groupId);
            pstmt.setString(6, senderUsername);
            if (pstmt.executeUpdate() == 0) {
                return null;
            }

            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    return getMessageById(rs.getInt(1));
                }
            }
        } catch (SQLException e) {
            System.err.println("[GroupMessageDAO] Lỗi lưu tin nhắn nhóm: " + e.getMessage());
        }
        return null;
    }

    public static GroupMessage getMessageById(int id) {
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(SELECT_MESSAGE + "WHERE m.id = ?")) {

            pstmt.setInt(1, id);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return readMessage(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("[GroupMessageDAO] Lỗi lấy tin nhắn nhóm: " + e.getMessage());
        }
        return null;
    }

    public static List<GroupMessage> getHistory(int groupId, int limit) {
        return getHistory(groupId, 0, limit);
    }

    // Lấy N tin nhắn
    public static List<GroupMessage> getHistory(int groupId, int beforeId, int limit) {
        List<GroupMessage> list = new ArrayList<>();
        int upperId = beforeId > 0 ? beforeId : Integer.MAX_VALUE;
        String sql = "SELECT * FROM (" + SELECT_MESSAGE
                + "WHERE m.group_id = ? AND m.id < ? ORDER BY m.id DESC LIMIT ?) ORDER BY id ASC";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, groupId);
            pstmt.setInt(2, upperId);
            pstmt.setInt(3, limit);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(readMessage(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[GroupMessageDAO] Lỗi lấy lịch sử nhóm: " + e.getMessage());
        }
        return list;
    }

    // Tìm tin nhắn khớp từ khóa trong nhóm
    public static List<GroupMessage> searchMessages(int groupId, String keyword, int limit) {
        return searchMessages(groupId, keyword, 0, limit);
    }

    public static List<GroupMessage> searchMessages(int groupId, String keyword, int beforeId, int limit) {
        List<GroupMessage> list = new ArrayList<>();
        String normalized = MessageSearchUtil.normalizeKeyword(keyword);
        if (groupId <= 0 || normalized.isEmpty() || limit <= 0) {
            return list;
        }

        int upperId = beforeId > 0 ? beforeId : Integer.MAX_VALUE;
        String sql = SELECT_MESSAGE
                + "WHERE m.group_id = ? AND m.id < ? AND m.is_recalled = 0 ORDER BY m.id DESC";

        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, groupId);
            pstmt.setInt(2, upperId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    if (MessageSearchUtil.matches(rs.getString("content"), normalized)) {
                        list.add(readMessage(rs));
                        if (list.size() >= limit) {
                            break;
                        }
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[GroupMessageDAO] Lỗi tìm kiếm tin nhắn nhóm: " + e.getMessage());
        }
        return list;
    }

    public static boolean recallMessage(int messageId, String senderUsername) {
        String sql = "UPDATE group_messages SET content = '', is_recalled = 1 "
                + "WHERE id = ? AND sender_username = ? AND is_recalled = 0 "
                + "AND EXISTS (SELECT 1 FROM group_members gm "
                + "WHERE gm.group_id = group_messages.group_id AND gm.username = ?)";
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, messageId);
            pstmt.setString(2, senderUsername);
            pstmt.setString(3, senderUsername);
            return pstmt.executeUpdate() == 1;
        } catch (SQLException e) {
            System.err.println("[GroupMessageDAO] Lỗi thu hồi tin nhắn: " + e.getMessage());
            return false;
        }
    }

    public static boolean editMessage(int messageId, String senderUsername, String newContent) {
        String sql = "UPDATE group_messages SET content = ?, is_edited = 1 "
                + "WHERE id = ? AND sender_username = ? AND is_recalled = 0 "
                + "AND EXISTS (SELECT 1 FROM group_members gm "
                + "WHERE gm.group_id = group_messages.group_id AND gm.username = ?)";
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newContent);
            pstmt.setInt(2, messageId);
            pstmt.setString(3, senderUsername);
            pstmt.setString(4, senderUsername);
            return pstmt.executeUpdate() == 1;
        } catch (SQLException e) {
            System.err.println("[GroupMessageDAO] Lỗi sửa tin nhắn: " + e.getMessage());
            return false;
        }
    }

    // Đọc một dòng thành GroupMessage
    private static GroupMessage readMessage(ResultSet rs) throws SQLException {
        String sender = rs.getString("sender_username");
        String fullName = rs.getString("full_name");
        boolean isRecalled = rs.getInt("is_recalled") == 1;
        int rawReplyId = rs.getInt("reply_to_message_id");
        Integer replyToMessageId = (!isRecalled && !rs.wasNull() && rawReplyId > 0) ? rawReplyId : null;
        String replySender = null;
        String replySenderFullName = null;
        String replyContent = null;
        Boolean replyRecalled = null;
        if (replyToMessageId != null) {
            replySender = rs.getString("reply_sender_username");
            String rFullName = rs.getString("reply_sender_full_name");
            replySenderFullName = (rFullName != null && !rFullName.isEmpty()) ? rFullName : replySender;
            boolean parentMissing = replySender == null;
            boolean parentRecalled = parentMissing || rs.getInt("reply_is_recalled") == 1;
            replyRecalled = parentRecalled;
            replyContent = parentRecalled ? "" : rs.getString("reply_content");
            if (replySender == null) {
                replySender = "";
                replySenderFullName = "";
            }
        }
        return new GroupMessage(
                rs.getInt("id"),
                rs.getInt("group_id"),
                sender,
                fullName != null ? fullName : sender,
                rs.getString("content"),
                rs.getString("sent_at"),
                isRecalled,
                rs.getInt("is_edited") == 1,
                replyToMessageId,
                replySender,
                replySenderFullName,
                replyContent,
                replyRecalled);
    }
}
