package com.example.finalproject.test;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Dữ liệu Listening Thi thử Part 1–4 chuẩn hóa từ mock_tests/testNN/partNN.
 * Unit là một audio: P1/P2 có một Item, P3/P4 gom ba Item con. Không phụ thuộc Android.
 */
final class ListeningMockData {
    private ListeningMockData() {}

    static final class Item {
        final String id;
        final String path;
        final int questionNumber;
        final String question;
        final String optionA;
        final String optionB;
        final String optionC;
        final String optionD;
        final String correctAnswer;
        final String explanation;

        Item(String id, String path, int questionNumber, String question,
             String optionA, String optionB, String optionC, String optionD,
             String correctAnswer, String explanation) {
            this.id = id;
            this.path = path;
            this.questionNumber = questionNumber;
            this.question = question;
            this.optionA = optionA;
            this.optionB = optionB;
            this.optionC = optionC;
            this.optionD = optionD;
            this.correctAnswer = correctAnswer;
            this.explanation = explanation;
        }
    }

    static final class Unit {
        final int part;
        final String id;
        final String path;
        final Integer declaredPart;
        final String audioUrl;
        final String audioText;
        final String imageUrl;
        final List<Item> questions;

        Unit(int part, String id, String path, Integer declaredPart, String audioUrl,
             String audioText, String imageUrl, List<Item> questions) {
            this.part = part;
            this.id = id;
            this.path = path;
            this.declaredPart = declaredPart;
            this.audioUrl = audioUrl;
            this.audioText = audioText;
            this.imageUrl = imageUrl;
            this.questions = questions == null
                    ? Collections.<Item>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(questions));
        }
    }

    static Unit flatUnit(int part, String path, Map<String, ?> fields) {
        // P1/P2 mỗi document vừa là unit vừa là câu; wrap một Item để renderer dùng chung API.
        if (fields == null) return null;
        String id = tail(path);
        Item item = item(path, fields);
        return new Unit(part, id, path, integer(fields, "part"),
                text(fields, "audioUrl"), text(fields, "audioText"),
                text(fields, "imageUrl"), Collections.singletonList(item));
    }

    static Unit groupedUnit(int part, String path, Map<String, ?> fields, List<Item> children) {
        // P3/P4 lấy metadata/audio từ parent và danh sách câu đã sort từ collection questions.
        if (fields == null) return null;
        String id = tail(path);
        return new Unit(part, id, path, integer(fields, "part"),
                text(fields, "audioUrl"), text(fields, "audioText"),
                text(fields, "imageUrl"), children);
    }

    static Item item(String path, Map<String, ?> fields) {
        if (fields == null) return null;
        Integer number = integer(fields, "questionNumber");
        return new Item(tail(path), path, number == null ? -1 : number,
                text(fields, "question"), text(fields, "optionA"), text(fields, "optionB"),
                text(fields, "optionC"), text(fields, "optionD"),
                text(fields, "correctAnswer"), text(fields, "explanation"));
    }

    static List<Item> sortItems(List<Item> items) {
        List<Item> sorted = new ArrayList<>(items);
        Collections.sort(sorted, new Comparator<Item>() {
            @Override public int compare(Item a, Item b) {
                if (a == null && b == null) return 0;
                if (a == null) return 1;
                if (b == null) return -1;
                int byNumber = Integer.compare(a.questionNumber, b.questionNumber);
                if (byNumber != 0) return byNumber;
                return a.id.compareTo(b.id);
            }
        });
        return sorted;
    }

    /** Sắp xếp unit theo số câu đầu tiên (số học), không theo thứ tự chuỗi doc ID. */
    static List<Unit> sortUnits(List<Unit> units) {
        List<Unit> sorted = new ArrayList<>(units);
        Collections.sort(sorted, new Comparator<Unit>() {
            @Override public int compare(Unit a, Unit b) {
                if (a == null && b == null) return 0;
                if (a == null) return 1;
                if (b == null) return -1;
                int byNumber = Integer.compare(firstNumber(a), firstNumber(b));
                if (byNumber != 0) return byNumber;
                int byId = Integer.compare(numericId(a.id), numericId(b.id));
                if (byId != 0) return byId;
                return a.id.compareTo(b.id);
            }
        });
        return sorted;
    }

    private static int firstNumber(Unit unit) {
        if (unit.questions.isEmpty() || unit.questions.get(0) == null) {
            int fromId = numericId(unit.id);
            return fromId < 0 ? Integer.MAX_VALUE : fromId;
        }
        int number = unit.questions.get(0).questionNumber;
        if (number > 0) return number;
        int fromId = numericId(unit.id);
        return fromId < 0 ? Integer.MAX_VALUE : fromId;
    }

    static int numericId(String id) {
        if (id == null || !id.matches("q\\d+")) return -1;
        try {
            return Integer.parseInt(id.substring(1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Trả về null nếu dữ liệu hợp lệ cho Part; ngược lại trả về thông báo lỗi rõ ràng.
     * Ảnh của Part 3–4 là tuỳ chọn (không bắt buộc để tránh crash khi thiếu).
     */
    static String validate(int part, List<Unit> units) {
        // Chốt số unit/câu và các field bắt buộc trước render: 6+25 câu đơn, 13+10 nhóm ba câu.
        if (part < 1 || part > 4) return "Part Listening không hợp lệ: " + part;
        if (units == null || units.isEmpty()) return "Thiếu dữ liệu Part " + part + ".";
        int expectedUnits;
        int perUnit;
        int expectedFirst;
        int expectedLast;
        switch (part) {
            case 1: expectedUnits = 6; perUnit = 1; expectedFirst = 1; expectedLast = 6; break;
            case 2: expectedUnits = 25; perUnit = 1; expectedFirst = 7; expectedLast = 31; break;
            case 3: expectedUnits = 13; perUnit = 3; expectedFirst = 32; expectedLast = 70; break;
            default: expectedUnits = 10; perUnit = 3; expectedFirst = 71; expectedLast = 100; break;
        }
        int expectedQuestions = expectedUnits * perUnit;
        if (units.size() != expectedUnits) {
            if (part == 3) {
                return "Part 3 phải có đúng 13 unit (hiện có " + units.size() + ").";
            }
            if (part == 4) {
                return "Part 4 phải có đúng 10 unit (hiện có " + units.size() + ").";
            }
            return "Part " + part + " phải có đúng " + expectedQuestions + " câu hỏi (hiện có "
                    + units.size() + ").";
        }
        Set<String> unitIds = new HashSet<>();
        Set<String> itemPaths = new HashSet<>();
        List<Integer> numbers = new ArrayList<>();
        for (Unit unit : units) {
            if (unit == null) return "Thiếu dữ liệu unit ở Part " + part + ".";
            if (unit.id == null || unit.id.isEmpty() || numericId(unit.id) < 0) {
                return "ID unit không hợp lệ ở Part " + part + ": " + unit.id;
            }
            if (!unitIds.add(unit.id)) {
                return "Trùng unit " + unit.id + " ở Part " + part + ".";
            }
            if (!validUnitPath(part, unit.path, unit.id)) {
                return "Part " + part + " unit " + unit.id
                        + " có đường dẫn không hợp lệ: " + unit.path;
            }
            if (unit.declaredPart == null || unit.declaredPart != part) {
                return "Part " + part + " unit " + unit.id + " thiếu hoặc sai trường part.";
            }
            if (!https(unit.audioUrl)) {
                return "Part " + part + " unit " + unit.id + " thiếu hoặc sai audioUrl.";
            }
            if (part == 1 && !https(unit.imageUrl)) {
                return "Part 1 câu " + unit.id + " thiếu hoặc sai imageUrl.";
            }
            if ((part == 3 || part == 4) && !empty(unit.imageUrl) && !https(unit.imageUrl)) {
                return "Part " + part + " unit " + unit.id + " có imageUrl không hợp lệ.";
            }
            if (unit.questions == null || unit.questions.size() != perUnit) {
                int count = unit.questions == null ? 0 : unit.questions.size();
                if (part == 3 || part == 4) {
                    return "Part " + part + " unit " + unit.id
                            + " phải có đúng 3 câu hỏi (hiện có " + count + ").";
                }
                return "Part " + part + " câu " + unit.id + " thiếu dữ liệu câu hỏi.";
            }
            int firstItemNumber = -1;
            for (int index = 0; index < unit.questions.size(); index++) {
                Item item = unit.questions.get(index);
                if (item == null) return "Thiếu dữ liệu câu hỏi ở unit " + unit.id + ".";
                if (item.id == null || item.id.isEmpty() || numericId(item.id) < 0) {
                    return "ID câu hỏi không hợp lệ ở unit " + unit.id + ": " + item.id;
                }
                if (item.questionNumber <= 0) {
                    return "Thiếu questionNumber ở câu " + item.id + ".";
                }
                if (numericId(item.id) != item.questionNumber) {
                    return "questionNumber lệch với ID ở câu " + item.id + ".";
                }
                if (!validItemPath(part, unit, item)) {
                    return "Part " + part + " câu " + item.id
                            + " có đường dẫn không hợp lệ: " + item.path;
                }
                if (!itemPaths.add(item.path)) {
                    return "Trùng đường dẫn câu hỏi " + item.path + ".";
                }
                if (firstItemNumber < 0) firstItemNumber = item.questionNumber;
                numbers.add(item.questionNumber);
                String error = validateItem(part, item);
                if (error != null) return error;
            }
            if ((part == 3 || part == 4) && numericId(unit.id) != firstItemNumber) {
                return "Unit " + unit.id + " không khớp số câu hỏi đầu tiên.";
            }
        }
        if (numbers.size() != expectedQuestions) {
            return "Part " + part + " phải có đúng " + expectedQuestions + " câu hỏi (hiện có "
                    + numbers.size() + ").";
        }
        Collections.sort(numbers);
        for (int i = 0; i < numbers.size(); i++) {
            if (numbers.get(i) != expectedFirst + i) {
                return "Part " + part + " phải có questionNumber liên tục từ "
                        + expectedFirst + " đến " + expectedLast + ".";
            }
        }
        return null;
    }

    private static String validateItem(int part, Item item) {
        if (part == 2) {
            if (!present(item.optionA) || !present(item.optionB) || !present(item.optionC)) {
                return "Part 2 câu " + item.id + " thiếu đáp án A–C.";
            }
            if (!empty(item.optionD)) {
                return "Part 2 câu " + item.id + " chỉ được có 3 đáp án A–C.";
            }
        } else {
            if (!present(item.optionA) || !present(item.optionB)
                    || !present(item.optionC) || !present(item.optionD)) {
                return "Part " + part + " câu " + item.id + " thiếu đáp án A–D.";
            }
        }
        // Part 1 không dùng nội dung câu hỏi (question rỗng hoặc thiếu đều hợp lệ).
        if (part != 1 && !present(item.question)) {
            return "Part " + part + " câu " + item.id + " thiếu nội dung câu hỏi.";
        }
        String key = item.correctAnswer == null ? "" : item.correctAnswer.trim();
        if (part == 2 ? !key.matches("[A-C]") : !key.matches("[A-D]")) {
            return "Part " + part + " câu " + item.id + " thiếu hoặc sai correctAnswer.";
        }
        return null;
    }

    /** Số ảnh kỳ vọng cho Part 3 (3) / Part 4 (2); ảnh vẫn được phép thiếu. */
    static int expectedImageCount(int part) {
        if (part == 3) return 3;
        if (part == 4) return 2;
        if (part == 1) return 6;
        return 0;
    }

    static Map<String, Unit> byPath(List<Unit> units) {
        Map<String, Unit> map = new HashMap<>();
        for (Unit unit : units) map.put(unit.path, unit);
        return map;
    }

    private static boolean present(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static boolean empty(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static boolean https(String url) {
        if (url == null || url.isEmpty()) return false;
        if (url.contains(" ") || url.contains("\n") || url.contains("\r")
                || url.contains("\t")) {
            return false;
        }
        try {
            URI uri = new URI(url);
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            String host = uri.getHost();
            if (host == null || host.isEmpty()) return false;
            if (host.startsWith(".") || host.endsWith(".") || host.indexOf('.') < 0) {
                return false;
            }
            return true;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private static boolean validUnitPath(int part, String path, String id) {
        if (path == null || id == null || id.isEmpty()) return false;
        String prefix = String.format(Locale.US, "mock_tests/test\\d{2}/part%02d/", part);
        return path.matches(prefix + "q\\d+") && path.endsWith("/" + id);
    }

    private static boolean validItemPath(int part, Unit unit, Item item) {
        if (item.path == null || unit.path == null || item.id == null) return false;
        if (part <= 2) return item.path.equals(unit.path);
        return item.path.equals(unit.path + "/questions/" + item.id);
    }

    private static String tail(String path) {
        if (path == null) return "";
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    private static String text(Map<String, ?> fields, String key) {
        if (fields == null) return null;
        Object value = fields.get(key);
        return value instanceof String ? (String) value : null;
    }

    private static Integer integer(Map<String, ?> fields, String key) {
        if (fields == null) return null;
        Object value = fields.get(key);
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof Long) {
            long longValue = (Long) value;
            if (longValue < Integer.MIN_VALUE || longValue > Integer.MAX_VALUE) return null;
            return (int) longValue;
        }
        if (value instanceof Number) {
            Number number = (Number) value;
            double doubleValue = number.doubleValue();
            if (Double.isNaN(doubleValue) || Double.isInfinite(doubleValue)) return null;
            int intValue = number.intValue();
            if ((double) intValue != doubleValue) return null;
            return intValue;
        }
        if (value instanceof String && !((String) value).isEmpty()) {
            try {
                return Integer.parseInt(((String) value).trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
