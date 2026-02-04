import java.awt.*;
import java.awt.event.*;
import java.awt.print.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.*;

public class ExamInvigilationPlanner extends JFrame {

    // --------------------- Data Classes ---------------------
    static class Exam {
        int id;
        String name;
        String timeSlot;
        Set<Integer> conflicts;

        public Exam(int id, String name, String timeSlot) {
            this.id = id;
            this.name = name;
            this.timeSlot = timeSlot;
            this.conflicts = new HashSet<>();
        }

        public boolean isConflict(Exam other) {
            return this.timeSlot.equals(other.timeSlot);
        }
    }

    static class Teacher {
        int id;
        String name;
        Set<String> unavailableSlots;

        public Teacher(int id, String name, Set<String> unavailableSlots) {
            this.id = id;
            this.name = name;
            this.unavailableSlots = unavailableSlots;
        }

        public boolean isAvailable(String timeSlot) {
            return !unavailableSlots.contains(timeSlot);
        }
    }

    static class ScheduleRecord {
        String timestamp;
        String scheduleDetails;
        Map<Integer, Integer> assignments;

        public ScheduleRecord(String details, Map<Integer, Integer> assignments) {
            this.timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
            this.scheduleDetails = details;
            this.assignments = new HashMap<>(assignments);
        }

        @Override
        public String toString() {
            return timestamp + " - " + scheduleDetails.split("\n")[0];
        }
        
        public String toCSV() {
            StringBuilder sb = new StringBuilder();
            sb.append("\"").append(timestamp).append("\",\"");
            sb.append(scheduleDetails.replace("\"", "\"\"")).append("\"");
            
            if (!assignments.isEmpty()) {
                sb.append(",\"");
                boolean first = true;
                for (Map.Entry<Integer, Integer> entry : assignments.entrySet()) {
                    if (!first) sb.append(";");
                    sb.append(entry.getKey()).append(":").append(entry.getValue());
                    first = false;
                }
                sb.append("\"");
            }
            
            return sb.toString();
        }
        
        public static ScheduleRecord fromCSV(String csvLine) {
            try {
                // Split while handling quoted fields
                String[] parts = csvLine.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1);
                if (parts.length < 2) return null;
                
                // Remove surrounding quotes and clean data
                String timestamp = parts[0].replaceAll("^\"|\"$", "").trim();
                String details = parts[1].replaceAll("^\"|\"$", "").trim();
                
                Map<Integer, Integer> assignments = new HashMap<>();
                if (parts.length > 2 && !parts[2].isEmpty()) {
                    String assignmentsStr = parts[2].replaceAll("^\"|\"$", "").trim();
                    if (!assignmentsStr.isEmpty()) {
                        String[] pairs = assignmentsStr.split(";");
                        for (String pair : pairs) {
                            String[] kv = pair.split(":");
                            if (kv.length == 2) {
                                try {
                                    assignments.put(Integer.parseInt(kv[0].trim()), 
                                                  Integer.parseInt(kv[1].trim()));
                                } catch (NumberFormatException e) {
                                    System.err.println("Error parsing assignment: " + pair);
                                }
                            }
                        }
                    }
                }
                
                ScheduleRecord record = new ScheduleRecord(details, assignments);
                record.timestamp = timestamp; // Preserve original timestamp
                return record;
            } catch (Exception e) {
                System.err.println("Error parsing CSV line: " + csvLine);
                e.printStackTrace();
                return null;
            }
        }
    }

    // --------------------- GUI Components ---------------------
    private final Color BACKGROUND_COLOR = new Color(18, 18, 18);
    private final Color PRIMARY_COLOR = new Color(0, 150, 255);
    private final Color SECONDARY_COLOR = new Color(40, 40, 40);  // Darkened slightly for better contrast
    private final Color TEXT_COLOR = new Color(240, 240, 240);    // Brighter text for better visibility

    private final JTextField examNameField = createFuturisticTextField();
    private final JTextField examSlotField = createFuturisticTextField();
    private final JButton addExamButton = createEnhancedButton("➕ Add Exam", new Color(70, 130, 180));

    private final JTextField teacherNameField = createFuturisticTextField();
    private final JTextField unavailableField = createFuturisticTextField();
    private final JButton addTeacherButton = createEnhancedButton("👤 Add Teacher", new Color(60, 179, 113));

    private final JButton scheduleButton = createEnhancedButton("🚀 Generate Schedule", new Color(34, 139, 34));
    private final JButton printButton = createEnhancedButton("🖨️ Print Schedule", new Color(210, 105, 30));
    private final JButton clearButton = createEnhancedButton("🧹 Clear All", new Color(178, 34, 34));
    private final JButton saveHistoryButton = createEnhancedButton("💾 Save History", new Color(138, 43, 226));
    private final JButton loadHistoryButton = createEnhancedButton("📂 Load History", new Color(0, 139, 139));
    private final JButton openFileButton = createEnhancedButton("📂 Open File Location", new Color(72, 61, 139));

    private final JTextArea outputArea = createFuturisticTextArea();
    private final JList<ScheduleRecord> historyList = new JList<>();
    private final DefaultListModel<ScheduleRecord> historyModel = new DefaultListModel<>();

    private final List<Exam> examList = new ArrayList<>();
    private final List<Teacher> teacherList = new ArrayList<>();
    private final List<ScheduleRecord> scheduleHistory = new ArrayList<>();
    private int examCounter = 0;
    private int teacherCounter = 0;

    private File currentHistoryFile;

    public ExamInvigilationPlanner() {
        setTitle("🚀 Exam Invigilation Planner");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(BACKGROUND_COLOR);

        // Initialize history file in user's home directory
        currentHistoryFile = new File(System.getProperty("user.home"), "exam_schedule_history.csv");

        // Create main panel
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBackground(BACKGROUND_COLOR);
        mainPanel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        // Input panel
        JPanel inputPanel = new JPanel(new GridLayout(2, 1, 10, 10));
        inputPanel.setBackground(BACKGROUND_COLOR);

        // Exam Panel
        JPanel examPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        examPanel.setBackground(SECONDARY_COLOR);
        examPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        examPanel.add(createFuturisticLabel("Exam Name:"));
        examPanel.add(examNameField);
        examPanel.add(createFuturisticLabel("Time Slot:"));
        examPanel.add(examSlotField);
        examPanel.add(addExamButton);

        // Teacher Panel
        JPanel teacherPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        teacherPanel.setBackground(SECONDARY_COLOR);
        teacherPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        teacherPanel.add(createFuturisticLabel("Teacher Name:"));
        teacherPanel.add(teacherNameField);
        teacherPanel.add(createFuturisticLabel("Unavailable Slots (comma):"));
        teacherPanel.add(unavailableField);
        teacherPanel.add(addTeacherButton);

        inputPanel.add(examPanel);
        inputPanel.add(teacherPanel);

        // Action Buttons Panel
        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        actionPanel.setBackground(BACKGROUND_COLOR);
        actionPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0));
        actionPanel.add(scheduleButton);
        actionPanel.add(printButton);
        actionPanel.add(clearButton);
        actionPanel.add(saveHistoryButton);
        actionPanel.add(loadHistoryButton);
        actionPanel.add(openFileButton);

        // Output Panel
        JPanel outputPanel = new JPanel(new BorderLayout());
        outputPanel.setBorder(createTitledBorder("📋 Schedule Output"));
        outputPanel.setBackground(SECONDARY_COLOR);

        outputArea.setFont(new Font("Consolas", Font.PLAIN, 14));
        JScrollPane outputScroll = new JScrollPane(outputArea);
        outputScroll.setBorder(BorderFactory.createEmptyBorder());
        outputScroll.getViewport().setBackground(SECONDARY_COLOR);
        outputPanel.add(outputScroll, BorderLayout.CENTER);

        // History Panel
        JPanel historyPanel = new JPanel(new BorderLayout());
        historyPanel.setBorder(createTitledBorder("⏳ Schedule History"));
        historyPanel.setBackground(SECONDARY_COLOR);

        historyList.setModel(historyModel);
        historyList.setCellRenderer(new HistoryListRenderer());
        historyList.setBackground(SECONDARY_COLOR);
        historyList.setForeground(TEXT_COLOR);
        historyList.setSelectionBackground(PRIMARY_COLOR);
        historyList.setSelectionForeground(Color.WHITE);
        historyList.setFont(new Font("Segoe UI", Font.PLAIN, 13));  // Increased font size
        JScrollPane historyScroll = new JScrollPane(historyList);
        historyScroll.setBorder(BorderFactory.createEmptyBorder());
        historyScroll.setPreferredSize(new Dimension(300, 0));
        historyPanel.add(historyScroll, BorderLayout.CENTER);

        // Add components to main panel
        mainPanel.add(inputPanel, BorderLayout.NORTH);
        mainPanel.add(actionPanel, BorderLayout.CENTER);
        mainPanel.add(outputPanel, BorderLayout.SOUTH);

        // Add history panel to the right
        add(mainPanel, BorderLayout.CENTER);
        add(historyPanel, BorderLayout.EAST);

        // Button Actions
        addExamButton.addActionListener(e -> addExam());
        addTeacherButton.addActionListener(e -> addTeacher());
        scheduleButton.addActionListener(e -> generateSchedule());
        printButton.addActionListener(e -> printSchedule());
        clearButton.addActionListener(e -> clearAll());
        saveHistoryButton.addActionListener(e -> saveHistoryToCSV());
        loadHistoryButton.addActionListener(e -> loadHistoryFromCSV());
        openFileButton.addActionListener(e -> openFileLocation());

        // History list selection listener
        historyList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                ScheduleRecord record = historyList.getSelectedValue();
                if (record != null) {
                    outputArea.setText(record.scheduleDetails);
                }
            }
        });

        // Load history on startup
        loadHistoryFromCSV();

        // Set window properties
        setSize(1200, 700);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);
        setVisible(true);
    }

    // --------------------- Helper Methods ---------------------
    private Border createTitledBorder(String title) {
        TitledBorder border = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(PRIMARY_COLOR, 2),
                title,
                TitledBorder.LEFT,
                TitledBorder.TOP,
                new Font("Segoe UI", Font.BOLD, 14),
                TEXT_COLOR);
        border.setTitlePosition(TitledBorder.TOP);
        return border;
    }

    private JLabel createFuturisticLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", Font.BOLD, 14));  // Increased font size
        label.setForeground(TEXT_COLOR);
        return label;
    }

    private JTextField createFuturisticTextField() {
        JTextField field = new JTextField(15);
        field.setFont(new Font("Segoe UI", Font.PLAIN, 14));  // Increased font size
        field.setForeground(TEXT_COLOR);
        field.setBackground(new Color(60, 60, 60));  // Lighter background for better contrast
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(100, 100, 100), 1),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        field.setCaretColor(PRIMARY_COLOR);
        return field;
    }

    private JTextArea createFuturisticTextArea() {
        JTextArea area = new JTextArea();
        area.setFont(new Font("Consolas", Font.PLAIN, 14));
        area.setForeground(new Color(220, 255, 220));  // Brighter text color
        area.setBackground(new Color(50, 50, 50));    // Slightly lighter background
        area.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        return area;
    }

    private JButton createEnhancedButton(String text, Color bgColor) {
        JButton button = new JButton(text);
        button.setFocusPainted(false);
        button.setBackground(bgColor);
        button.setForeground(Color.black);
        button.setFont(new Font("Segoe UI", Font.BOLD, 14));  // Increased font size
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createRaisedBevelBorder(),
                BorderFactory.createEmptyBorder(8, 15, 8, 15)));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        button.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                button.setBackground(brighter(bgColor, 1.3f));
                button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLoweredBevelBorder(),
                    BorderFactory.createEmptyBorder(8, 15, 8, 15)));
            }

            public void mouseExited(MouseEvent e) {
                button.setBackground(bgColor);
                button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createRaisedBevelBorder(),
                    BorderFactory.createEmptyBorder(8, 15, 8, 15)));
            }
        });

        return button;
    }

    private Color brighter(Color color, float factor) {
        int r = color.getRed();
        int g = color.getGreen();
        int b = color.getBlue();
        
        r = Math.min((int)(r * factor), 255);
        g = Math.min((int)(g * factor), 255);
        b = Math.min((int)(b * factor), 255);
        
        return new Color(r, g, b);
    }

    // --------------------- Action Methods ---------------------
    private void addExam() {
        String name = examNameField.getText().trim();
        String slot = examSlotField.getText().trim();
        if (!name.isEmpty() && !slot.isEmpty()) {
            examList.add(new Exam(examCounter++, name, slot));
            outputArea.append("✅ Exam added: " + name + " at " + slot + "\n");
            examNameField.setText("");
            examSlotField.setText("");
            examNameField.requestFocus();
        } else {
            JOptionPane.showMessageDialog(this, 
                "Please enter exam name and time slot.", 
                "Input Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void addTeacher() {
        String name = teacherNameField.getText().trim();
        String slots = unavailableField.getText().trim();
        if (!name.isEmpty()) {
            Set<String> set = new HashSet<>();
            if (!slots.isEmpty()) {
                String[] arr = slots.split(",");
                for (String s : arr) set.add(s.trim());
            }
            teacherList.add(new Teacher(teacherCounter++, name, set));
            outputArea.append("✅ Teacher added: " + name + ", Unavailable: " + set + "\n");
            teacherNameField.setText("");
            unavailableField.setText("");
            teacherNameField.requestFocus();
        } else {
            JOptionPane.showMessageDialog(this, 
                "Please enter teacher name.", 
                "Input Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void generateSchedule() {
        if (examList.isEmpty() || teacherList.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "Please add at least one exam and one teacher first.", 
                "Scheduling Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        InvigilationScheduler scheduler = new InvigilationScheduler(examList, teacherList);
        boolean success = scheduler.assignTeachers();
        
        String scheduleText = scheduler.getScheduleString();
        outputArea.setText(scheduleText);
        
        if (success) {
            ScheduleRecord record = new ScheduleRecord(scheduleText, scheduler.examTeacherMap);
            scheduleHistory.add(record);
            historyModel.addElement(record);
            JOptionPane.showMessageDialog(this, 
                "Schedule generated successfully!", 
                "Success", JOptionPane.INFORMATION_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this, 
                "No valid schedule found with current constraints.", 
                "Scheduling Failed", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void printSchedule() {
        if (outputArea.getText().isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "No schedule to print. Please generate a schedule first.", 
                "Print Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            boolean complete = outputArea.print();
            if (complete) {
                JOptionPane.showMessageDialog(this, 
                    "Printing complete", "Print Status", 
                    JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, 
                    "Printing cancelled", "Print Status", 
                    JOptionPane.WARNING_MESSAGE);
            }
        } catch (PrinterException pe) {
            JOptionPane.showMessageDialog(this, 
                "Printing error: " + pe.getMessage(), 
                "Print Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void clearAll() {
        int confirm = JOptionPane.showConfirmDialog(this, 
            "Are you sure you want to clear all data?", 
            "Confirm Clear", JOptionPane.YES_NO_OPTION);
        
        if (confirm == JOptionPane.YES_OPTION) {
            examList.clear();
            teacherList.clear();
            scheduleHistory.clear();
            historyModel.clear();
            outputArea.setText("");
            examCounter = 0;
            teacherCounter = 0;
            
            examNameField.setText("");
            examSlotField.setText("");
            teacherNameField.setText("");
            unavailableField.setText("");
        }
    }

    private void saveHistoryToCSV() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setSelectedFile(currentHistoryFile);
        fileChooser.setDialogTitle("Save Schedule History");
