package com.azani.ui.Panels;

import com.azani.dao.InstitutionDAO;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.util.List;

public class ReportsPanel extends JPanel {

    // Shared colors for report panels and charts.
    private final Color bgApp = new Color(248, 250, 252);         // Slate 50
    private final Color cardSurface = Color.WHITE;                // Clean White
    private final Color textDark = new Color(15, 23, 42);         // Slate 900
    private final Color textMuted = new Color(100, 116, 139);     // Slate 500
    private final Color borderLight = new Color(226, 232, 240);   // Slate 200
    private final Color primaryAccent = new Color(14, 165, 233);  // Sky Blue 500
    private final Color dangerRed = new Color(239, 68, 68);       // Red 500

    private DefaultTableModel defaultersModel, disconnectedModel, infraModel, revenueModel, contactsModel, institutionChargesModel;
    private JTable disconnectedTable;
    private JLabel reportStatusLabel;
    private SwingWorker<ReportData, Void> reportWorker;
    private CategoryChargesChart categoryChargesChart;

    public ReportsPanel() {
        setLayout(new BorderLayout(0, 20)); 
        setBackground(bgApp);
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20)); 

        // --- 1. HEAD PANEL ---
        JPanel titlePanel = new JPanel(new BorderLayout());
        titlePanel.setBackground(cardSurface);
        titlePanel.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));
        
        JLabel title = new JLabel("Reports & Analytics");
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        title.setForeground(textDark);
        titlePanel.add(title, BorderLayout.WEST);

        reportStatusLabel = new JLabel(" ");
        reportStatusLabel.setForeground(textMuted);
        titlePanel.add(reportStatusLabel, BorderLayout.CENTER);

        JButton refreshBtn = new JButton("Refresh Data");
        refreshBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        refreshBtn.setPreferredSize(new Dimension(140, 40));
        refreshBtn.setBorderPainted(false);
        applyHoverEffect(refreshBtn, primaryAccent, new Color(2, 132, 199)); // Sky to Light Blue
        refreshBtn.addActionListener(e -> loadReportData());
        titlePanel.add(refreshBtn, BorderLayout.EAST);

        // --- 2. MAIN CONTENT PANEL ---
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(bgApp);

        // --- 3. TAB BUTTONS ---
        JPanel topSec = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 10));
        topSec.setBackground(bgApp);
        topSec.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        
        JButton defaultersBtn = new JButton("Defaulters");
        JButton disconnectedBtn = new JButton("Disconnected");
        JButton infraBtn = new JButton("Infrastructure");
        JButton revenueBtn = new JButton("Category Revenue");
        revenueBtn.setText("Category Charges");
        JButton contactsBtn = new JButton("Registered Institutions");
        JButton institutionChargesBtn = new JButton("Institution Services");
        
        JButton[] tabs = {defaultersBtn, disconnectedBtn, infraBtn, revenueBtn, contactsBtn, institutionChargesBtn};
        for (JButton btn : tabs) {
            styleTabButton(btn);
            topSec.add(btn);
        }
        setActiveTab(tabs, defaultersBtn); // Set initial active tab

        // --- 4. CARDS PANEL ---
        CardLayout cardLayout = new CardLayout();
        JPanel cardsPanel = new JPanel(cardLayout);
        cardsPanel.setBackground(cardSurface);
        cardsPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderLight, 1),
            BorderFactory.createEmptyBorder(10, 10, 10, 10)
        ));

        defaultersModel = new DefaultTableModel(new String[]{"ID", "Institution Name", "Category", "Monthly Bill", "Fine Surcharged"}, 0);
        cardsPanel.add(createTablePanel(defaultersModel, null), "DEFAULTERS");

        disconnectedModel = new DefaultTableModel(new String[]{"ID", "Institution Name", "Category", "Monthly", "Fine", "Reconnection", "Total Due"}, 0);
        disconnectedTable = new JTable(disconnectedModel);
        styleTable(disconnectedTable);
        disconnectedTable.setRowSelectionAllowed(true); 
        disconnectedTable.setSelectionBackground(new Color(241, 245, 249)); // Subtle selection color
        
        JPanel discPage = new JPanel(new BorderLayout());
        discPage.setBackground(cardSurface);
        discPage.add(new JScrollPane(disconnectedTable), BorderLayout.CENTER);
        
        JButton deleteBtn = new JButton("Permanently Delete Selected Client");
        deleteBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        deleteBtn.setPreferredSize(new Dimension(280, 40));
        deleteBtn.setBorderPainted(false);
        applyHoverEffect(deleteBtn, dangerRed, new Color(185, 28, 28)); // Dark red hover
        deleteBtn.addActionListener(e -> deleteDisconnectedClient());
        
        JPanel btnWrapper = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btnWrapper.setBackground(cardSurface);
        btnWrapper.setBorder(BorderFactory.createEmptyBorder(15, 0, 0, 0));
        btnWrapper.add(deleteBtn);
        discPage.add(btnWrapper, BorderLayout.SOUTH);
        cardsPanel.add(discPage, "DISCONNECTED");

        infraModel = new DefaultTableModel(new String[]{"ID", "Institution", "Category", "Ready", "PCs", "LAN Nodes", "PC Cost", "LAN Cost", "Legacy Hardware", "Installation", "Total Infrastructure Cost"}, 0);
        cardsPanel.add(createTablePanel(infraModel, null), "INFRA");

        revenueModel = new DefaultTableModel(new String[]{"Category", "Monthly Charges", "Overdue Fines", "Reconnection Fees", "Total Due"}, 0);
        categoryChargesChart = new CategoryChargesChart();
        JPanel revenuePage = new JPanel(new BorderLayout(0, 8));
        revenuePage.setBackground(cardSurface);
        JSplitPane revenueSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
            categoryChargesChart, createTablePanel(revenueModel, null));
        revenueSplit.setResizeWeight(0.45);
        revenueSplit.setDividerSize(6);
        revenueSplit.setBorder(null);
        revenueSplit.setContinuousLayout(true);
        revenuePage.add(revenueSplit, BorderLayout.CENTER);
        cardsPanel.add(revenuePage, "REVENUE");

        contactsModel = new DefaultTableModel(new String[]{"ID", "Institution", "Category", "Contact Person", "Phone", "Email", "Registered", "Bandwidth", "Monthly Cost", "Status"}, 0);
        cardsPanel.add(createTablePanel(contactsModel, null), "CONTACTS");

        institutionChargesModel = new DefaultTableModel(new String[]{"ID", "Institution", "Category", "Registration Fees", "Installation Fees", "Computer Fees", "LAN Fees", "Monthly Payments Received", "Late Payments Received", "Upgrade Payments Received", "Current Monthly Charge", "Overdue Fine", "Reconnection Fee", "Total Current/Initial Charges"}, 0);
        cardsPanel.add(createTablePanel(institutionChargesModel, null), "INSTITUTION_CHARGES");

        // --- 5. TAB SWAPPING ---
        defaultersBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "DEFAULTERS"); setActiveTab(tabs, defaultersBtn); });
        disconnectedBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "DISCONNECTED"); setActiveTab(tabs, disconnectedBtn); });
        infraBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "INFRA"); setActiveTab(tabs, infraBtn); });
        revenueBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "REVENUE"); setActiveTab(tabs, revenueBtn); });
        contactsBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "CONTACTS"); setActiveTab(tabs, contactsBtn); });
        institutionChargesBtn.addActionListener(e -> { cardLayout.show(cardsPanel, "INSTITUTION_CHARGES"); setActiveTab(tabs, institutionChargesBtn); });

        mainPanel.add(topSec, BorderLayout.NORTH);
        mainPanel.add(cardsPanel, BorderLayout.CENTER);
        add(titlePanel, BorderLayout.NORTH);
        add(mainPanel, BorderLayout.CENTER);

        loadReportData();
    }

    // --- LOGIC & HELPERS ---
    private void deleteDisconnectedClient() {
        int row = disconnectedTable.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Please select a disconnected client to delete.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String name = disconnectedModel.getValueAt(row, 1).toString();
        int confirm = JOptionPane.showConfirmDialog(this, "Permanently delete " + name + "?", "Confirm Wipe", JOptionPane.YES_NO_OPTION);
        
        if (confirm == JOptionPane.YES_OPTION) {
            reportStatusLabel.setText("Deleting " + name + "…");
            new SwingWorker<Boolean, Void>() {
                @Override
                protected Boolean doInBackground() {
                    return new InstitutionDAO().deleteInstitution(name);
                }

                @Override
                protected void done() {
                    try {
                        if (get()) {
                            JOptionPane.showMessageDialog(ReportsPanel.this, name + " has been wiped from the system.");
                            loadReportData();
                        } else {
                            reportStatusLabel.setText("Could not delete " + name);
                        }
                    } catch (Exception ex) {
                        reportStatusLabel.setText("Delete failed: " + ex.getMessage());
                    }
                }
            }.execute();
        }
    }

    private void setActiveTab(JButton[] allTabs, JButton active) {
        for (JButton btn : allTabs) {
            btn.setForeground(textMuted);
            btn.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        }
        active.setForeground(primaryAccent);
        active.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 3, 0, primaryAccent),
            BorderFactory.createEmptyBorder(8, 16, 5, 16)
        ));
    }

    private JPanel createTablePanel(DefaultTableModel model, JTable customTable) {
        JTable table = (customTable == null) ? new JTable(model) : customTable;
        if (customTable == null) styleTable(table);
        
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(cardSurface);
        
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(cardSurface);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private void styleTabButton(JButton btn) {
        btn.setFont(new Font("Segoe UI", Font.BOLD, 15));
        btn.setForeground(textMuted);
        btn.setBackground(bgApp);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false); 
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR)); 
        
        btn.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                if (btn.getForeground() != primaryAccent) {
                    btn.setForeground(textDark);
                }
            }
            public void mouseExited(java.awt.event.MouseEvent evt) {
                if (btn.getForeground() != primaryAccent) {
                    btn.setForeground(textMuted);
                }
            }
        });
    }

    private void applyHoverEffect(JButton btn, Color defaultColor, Color hoverColor) {
        btn.setBackground(defaultColor);
        btn.setForeground(Color.WHITE);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR)); 
        
        btn.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                btn.setBackground(hoverColor);
            }
            public void mouseExited(java.awt.event.MouseEvent evt) {
                btn.setBackground(defaultColor); 
            }
        });
    }

    private void styleTable(JTable table) {
        table.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        table.setForeground(textDark);
        table.setRowHeight(45);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(borderLight); 
        table.setIntercellSpacing(new Dimension(0, 0)); 
        table.setRowSelectionAllowed(false);
        table.setFillsViewportHeight(true);
        table.setDefaultEditor(Object.class, null);
        
        // Padded Cell Renderer for all columns
        DefaultTableCellRenderer paddedRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                ((JComponent) c).setBorder(BorderFactory.createEmptyBorder(0, 15, 0, 15));
                return c;
            }
        };
        
        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(paddedRenderer);
        }
        
        JTableHeader header = table.getTableHeader();
        header.setBackground(cardSurface);
        header.setForeground(textMuted);
        header.setFont(new Font("Segoe UI", Font.BOLD, 13));
        header.setPreferredSize(new Dimension(0, 45));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, borderLight));
        
        // Pad the headers too
        ((DefaultTableCellRenderer)header.getDefaultRenderer()).setHorizontalAlignment(JLabel.LEFT);
    }

    public void loadReportData() {
        // Report queries use the remote database, so keep them off Swing's event thread.
        if (reportWorker != null && !reportWorker.isDone()) return;

        defaultersModel.setRowCount(0);
        disconnectedModel.setRowCount(0);
        infraModel.setRowCount(0);
        revenueModel.setRowCount(0);
        contactsModel.setRowCount(0);
        institutionChargesModel.setRowCount(0);
        
        reportStatusLabel.setText("Loading reports…");
        reportWorker = new SwingWorker<>() {
            @Override
            protected ReportData doInBackground() {
                InstitutionDAO dao = new InstitutionDAO();
                return new ReportData(
                    dao.getDefaultersReport(),
                    dao.getDisconnectedReport(),
                    dao.getInfrastructureReport(),
                    dao.getCategoryRevenueReport(),
                    dao.getContactsDirectory(),
                    dao.getInstitutionChargesReport()
                );
            }

            @Override
            protected void done() {
                try {
                    populateReports(get());
                    reportStatusLabel.setText("Reports updated");
                } catch (Exception ex) {
                    reportStatusLabel.setText("Could not load reports: " + ex.getMessage());
                    System.err.println("Error loading reports: " + ex.getMessage());
                }
            }
        };
        reportWorker.execute();
    }

    private void populateReports(ReportData data) {
        for (Object[] row : data.defaulters) {
            defaultersModel.addRow(new Object[]{row[0], row[1], row[2], "KSh " + row[3], "KSh " + row[4]});
        }
        for (Object[] row : data.disconnected) {
            disconnectedModel.addRow(new Object[]{row[0], row[1], row[2], currency(row[3]), currency(row[4]), currency(row[5]), currency(row[6])});
        }
        for (Object[] row : data.infrastructure) {
            infraModel.addRow(new Object[]{row[0], row[1], row[2], row[3], row[4], row[5], currency(row[6]), currency(row[7]), currency(row[8]), currency(row[9]), currency(row[10])});
        }
        for (Object[] row : data.revenue) {
            revenueModel.addRow(new Object[]{row[0], currency(row[1]), currency(row[2]), currency(row[3]), currency(row[4])});
        }
        categoryChargesChart.setData(data.revenue);
        for (Object[] row : data.contacts) {
            Object[] displayRow = row.clone();
            displayRow[7] = row[7] == null || ((Number) row[7]).intValue() == 0 ? "Pending" : row[7] + " Mbps";
            displayRow[8] = row[8] == null ? "—" : currency(row[8]);
            contactsModel.addRow(displayRow);
        }
        for (Object[] row : data.institutionCharges) {
            Object[] displayRow = row.clone();
            for (int index = 3; index < displayRow.length; index++) displayRow[index] = currency(displayRow[index]);
            institutionChargesModel.addRow(displayRow);
        }
    }

    private static final class ReportData {
        final List<Object[]> defaulters;
        final List<Object[]> disconnected;
        final List<Object[]> infrastructure;
        final List<Object[]> revenue;
        final List<Object[]> contacts;
        final List<Object[]> institutionCharges;

        ReportData(List<Object[]> defaulters, List<Object[]> disconnected,
                   List<Object[]> infrastructure, List<Object[]> revenue,
                   List<Object[]> contacts, List<Object[]> institutionCharges) {
            this.defaulters = defaulters;
            this.disconnected = disconnected;
            this.infrastructure = infrastructure;
            this.revenue = revenue;
            this.contacts = contacts;
            this.institutionCharges = institutionCharges;
        }
    }

    /** Swing-only grouped bar chart for category monthly charges, fines, and reconnection fees. */
    private final class CategoryChargesChart extends JPanel {
        private final Color[] seriesColors = {
            primaryAccent, new Color(245, 158, 11), new Color(139, 92, 246)
        };
        private final String[] seriesNames = {"Monthly", "Overdue fines", "Reconnection"};
        private List<Object[]> rows = List.of();

        CategoryChargesChart() {
            setBackground(cardSurface);
            setPreferredSize(new Dimension(500, 230));
            setMinimumSize(new Dimension(300, 150));
        }

        void setData(List<Object[]> rows) {
            this.rows = rows;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setFont(new Font("Segoe UI", Font.PLAIN, 11));

            int legendX = 16;
            for (int i = 0; i < seriesNames.length; i++) {
                g.setColor(seriesColors[i]);
                g.fillRoundRect(legendX, 10, 12, 12, 3, 3);
                g.setColor(textMuted);
                g.drawString(seriesNames[i], legendX + 17, 20);
                legendX += 105;
            }

            if (rows.isEmpty()) {
                g.setColor(textMuted);
                g.drawString("No category charge data available", 16, 52);
                g.dispose();
                return;
            }

            int left = 58, right = 16, top = 38, bottom = 32;
            int width = getWidth() - left - right;
            int height = getHeight() - top - bottom;
            if (width <= 0 || height <= 0) { g.dispose(); return; }

            double max = 0;
            for (Object[] row : rows) {
                for (int i = 1; i <= 3; i++) {
                    max = Math.max(max, ((Number) row[i]).doubleValue());
                }
            }
            if (max <= 0) max = 1;

            for (int tick = 0; tick <= 4; tick++) {
                int y = top + height - tick * height / 4;
                g.setColor(borderLight);
                g.drawLine(left, y, left + width, y);
                g.setColor(textMuted);
                g.drawString(compactAmount(max * tick / 4), 4, y + 4);
            }

            int slot = width / rows.size();
            int groupWidth = Math.min(72, Math.max(18, slot - 12));
            int barWidth = Math.max(3, groupWidth / 3 - 2);
            for (int category = 0; category < rows.size(); category++) {
                Object[] row = rows.get(category);
                int groupX = left + category * slot + (slot - groupWidth) / 2;
                for (int series = 0; series < 3; series++) {
                    double value = ((Number) row[series + 1]).doubleValue();
                    int barHeight = (int) Math.round(height * value / max);
                    int x = groupX + series * (barWidth + 2);
                    int y = top + height - barHeight;
                    g.setColor(seriesColors[series]);
                    g.fillRoundRect(x, y, barWidth, barHeight, 4, 4);
                }
                g.setColor(textMuted);
                String label = String.valueOf(row[0]);
                if (label.length() > 12) label = label.substring(0, 11) + "…";
                FontMetrics metrics = g.getFontMetrics();
                g.drawString(label, left + category * slot + (slot - metrics.stringWidth(label)) / 2,
                    top + height + 19);
            }
            g.dispose();
        }

        private String compactAmount(double amount) {
            if (amount >= 1_000_000) return String.format("%.1fM", amount / 1_000_000);
            if (amount >= 1_000) return String.format("%.0fK", amount / 1_000);
            return String.format("%.0f", amount);
        }
    }

    private String currency(Object value) {
        return String.format("KSh %,.2f", ((Number) value).doubleValue());
    }
}
