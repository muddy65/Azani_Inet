package com.azani.ui.Panels;

import com.azani.dao.InstitutionDAO;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.Vector;
import java.util.List;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;


/** Builds the dashboard cards, charts, recent-account list, and data refresh. */
public class HomePanel extends JPanel {
    
    // Dashboard colors.
    private final Color bgApp = new Color(248, 250, 252);         // Slate 50
    private final Color cardSurface = Color.WHITE;                // Clean White
    private final Color textDark = new Color(15, 23, 42);         // Slate 900
    private final Color textMuted = new Color(100, 116, 139);     // Slate 500
    private final Color borderLight = new Color(216, 230, 230);   // Slate 200
    private final Color primaryAccent = new Color(14, 165, 233);  // Sky Blue 500
    private final Color successGreen = new Color(16, 185, 129);   // Emerald 500
    private final Color warningOrange = new Color(245, 158, 11);  // Amber 500
    private final Color dangerRed = new Color(239, 68, 68);       // Red 500
    private final Color purpleAccent = new Color(139, 92, 246);   // Violet 500

    private JLabel totalInstitutionsLbl;
    private JLabel monthlyRevLbl;
    private JLabel activeDefaultersLbl;
    private JLabel pendingDisconnectsLbl;
    private JTable recentTable;
    private DefaultTableModel tableModel;
    private JLabel lifetimeRevLbl;
    private MonthlyRevenueChart monthlyRevenueChart;
    private InstitutionStatusChart institutionStatusChart;
    private SwingWorker<DashboardData, Void> dashboardWorker;
    private boolean dashboardRefreshPending;

    // Stores the constructor inputs in this new HomePanel object.
    public HomePanel() {
        setLayout(new BorderLayout());
        setBackground(bgApp);

        // ---------------------------------------------------------
        // 1. TOP MASTER PANEL (Holds the Header and the Cards)
        // ---------------------------------------------------------
        JPanel topMasterPanel = new JPanel(new BorderLayout());
        topMasterPanel.setBackground(bgApp);

        // --- Header Section ---
        JPanel dashPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 15));
        dashPanel.setBackground(cardSurface);

        JLabel dashText = new JLabel("Dashboard Overview");
        dashText.setFont(new Font("Segoe UI", Font.BOLD, 22));
        dashText.setForeground(textDark);
        
        try {
            // Load the icon as a classpath resource so packaged builds can find it.
            ImageIcon dashboardIcon = new ImageIcon(getClass().getResource("/com/azani/ui/icons/layout.png"));
            dashText.setIcon(dashboardIcon);
            dashText.setIconTextGap(15);
        } catch (Exception e) {
            System.out.println("Icon missing: layout.png");
        }
        
        dashPanel.add(dashText);
        topMasterPanel.add(dashPanel, BorderLayout.NORTH); 

        // --- Cards Section ---
        JPanel cardsWrapper = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 20));
        cardsWrapper.setBackground(bgApp);

        JPanel cardGrid = new JPanel(new GridLayout(1, 5, 15, 0));
        cardGrid.setBackground(bgApp);

        totalInstitutionsLbl = new JLabel("0");
        monthlyRevLbl = new JLabel("KSh 0");
        lifetimeRevLbl = new JLabel("KSh 0");
        activeDefaultersLbl = new JLabel("0");
        pendingDisconnectsLbl = new JLabel("0");

        // Each summary card uses an icon stored with the application resources.
        cardGrid.add(createSummaryCard("Active Institutions", totalInstitutionsLbl, "/com/azani/ui/icons/university.png", primaryAccent));
        cardGrid.add(createSummaryCard("Monthly Revenue", monthlyRevLbl, "/com/azani/ui/icons/monthlyRev.png", successGreen));
        cardGrid.add(createSummaryCard("Lifetime Revenue", lifetimeRevLbl, "/com/azani/ui/icons/monthlyRev.png", purpleAccent));
        cardGrid.add(createSummaryCard("Active Defaulters", activeDefaultersLbl, "/com/azani/ui/icons/user.png", warningOrange));
        cardGrid.add(createSummaryCard("Pending Disconnects", pendingDisconnectsLbl, "/com/azani/ui/icons/disconnected.png", dangerRed));

        cardsWrapper.add(cardGrid);
        topMasterPanel.add(cardsWrapper, BorderLayout.CENTER); 

        add(topMasterPanel, BorderLayout.NORTH);

        // --- CHARTS SECTION ---
        JPanel chartsPanel = new JPanel(new GridLayout(1, 2, 16, 0));
        chartsPanel.setBackground(bgApp);
        chartsPanel.setBorder(BorderFactory.createEmptyBorder(0, 20, 14, 20));
        monthlyRevenueChart = new MonthlyRevenueChart();
        institutionStatusChart = new InstitutionStatusChart();
        chartsPanel.add(createChartCard("Payments Received (Last 6 Months)", monthlyRevenueChart));
        chartsPanel.add(createChartCard("Institutions by Status", institutionStatusChart));

        JPanel dashboardContent = new JPanel(new BorderLayout());
        dashboardContent.setBackground(bgApp);
        dashboardContent.add(chartsPanel, BorderLayout.NORTH);

        // ---------------------------------------------------------
        // 2. TABLE SECTION 
        // ---------------------------------------------------------
        JPanel titlePanel = new JPanel(new BorderLayout());
        titlePanel.setBorder(BorderFactory.createEmptyBorder(5, 5, 15, 5)); 
        titlePanel.setBackground(cardSurface);

        JLabel titleLabel = new JLabel("Active Institutions");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        titleLabel.setForeground(textDark);

        JLabel viewLabel = new JLabel("View All");
        viewLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        viewLabel.setForeground(primaryAccent);
        viewLabel.setCursor(new Cursor(Cursor.HAND_CURSOR));

        titlePanel.add(titleLabel, BorderLayout.WEST);
        titlePanel.add(viewLabel, BorderLayout.EAST);

        JPanel tablePanel = new JPanel(new BorderLayout());
        tablePanel.setBackground(cardSurface);
        tablePanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createEmptyBorder(20, 20, 20, 20), 
            BorderFactory.createEmptyBorder(10, 10, 10, 10)  
        ));

        String[] columnNames = {"Index", "Institution Name", "Type", "Bandwidth", "Status"};
        
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override 
            // Returns false so dashboard table cells cannot be edited by the user.
            public boolean isCellEditable(int row, int column) {
                return false; 
            }
        };
        
        recentTable = new JTable(tableModel);
        recentTable.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        recentTable.setForeground(textDark);
        recentTable.setRowHeight(45);
        recentTable.setShowVerticalLines(false);
        recentTable.setShowHorizontalLines(true);
        recentTable.setGridColor(borderLight); 
        recentTable.setIntercellSpacing(new Dimension(0, 0)); 
        
        recentTable.setRowSelectionAllowed(false);
        recentTable.setColumnSelectionAllowed(false);
        recentTable.setCellSelectionEnabled(false);
        recentTable.setFocusable(false);
        
        // --- CUSTOM STATUS CELL RENDERER ---
        // Dynamically changes text color based on connection status
        recentTable.getColumnModel().getColumn(4).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            // Creates the visual component Swing uses to display one table cell.
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                String status = (String) value;
                setFont(new Font("Segoe UI", Font.BOLD, 13));
                
                if ("ACTIVE".equalsIgnoreCase(status)) {
                    setForeground(successGreen);
                } else if ("OVERDUE".equalsIgnoreCase(status)) {
                    setForeground(warningOrange);
                } else if ("DISCONNECTED".equalsIgnoreCase(status)) {
                    setForeground(dangerRed);
                } else {
                    setForeground(textMuted);
                }
                return c;
            }
        });
        
        JTableHeader header = recentTable.getTableHeader();
        header.setReorderingAllowed(false); 
        header.setBackground(cardSurface);
        header.setForeground(textMuted);
        header.setFont(new Font("Segoe UI", Font.BOLD, 13));
        header.setPreferredSize(new Dimension(0, 45));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, borderLight));

        JScrollPane sp = new JScrollPane(recentTable);
        sp.setBorder(BorderFactory.createEmptyBorder()); 
        recentTable.setFillsViewportHeight(true);
        sp.getViewport().setBackground(cardSurface);

        tablePanel.add(titlePanel, BorderLayout.NORTH);
        tablePanel.add(sp, BorderLayout.CENTER);

        dashboardContent.add(tablePanel, BorderLayout.CENTER);
        add(dashboardContent, BorderLayout.CENTER);
        
        loadRealData();
        
        this.addComponentListener(new ComponentAdapter() {
            @Override
            // Refreshes dashboard data when the dashboard becomes visible.
            public void componentShown(ComponentEvent e) {
                loadRealData();
            }
        });
    }

    // Builds one dashboard card with a title, value, icon, and accent color.
    private JPanel createSummaryCard(String title, JLabel valueLabel, String iconPath, Color accentColor) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(cardSurface);
        
        // Adds a bold colored accent strip to the left side of the card
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(4, 4, 4, 4, accentColor),
            BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));

        JPanel textPanel = new JPanel(new GridLayout(2, 1, 0, 5));
        textPanel.setBackground(cardSurface);
        
        JLabel lblTitle = new JLabel(title);
        lblTitle.setForeground(textMuted); 
        lblTitle.setFont(new Font("Segoe UI", Font.BOLD, 12));
        
        valueLabel.setForeground(textDark); 
        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 26));
        
        textPanel.add(lblTitle);
        textPanel.add(valueLabel);

        try {
            // Load the card icon from the application's resources.
            ImageIcon icon = new ImageIcon(getClass().getResource(iconPath));
            JLabel lblIcon = new JLabel(icon);
            lblIcon.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 15)); 
            card.add(lblIcon, BorderLayout.WEST);
        } catch (Exception e) {
            System.out.println("Icon missing: " + iconPath);
        }

        card.add(textPanel, BorderLayout.CENTER);

        return card;
    }

    // Places a chart in a titled dashboard card and returns the panel.
    private JPanel createChartCard(String title, JPanel chart) {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setBackground(cardSurface);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderLight),
            BorderFactory.createEmptyBorder(10, 14, 8, 14)
        ));
        JLabel heading = new JLabel(title);
        heading.setFont(new Font("Segoe UI", Font.BOLD, 14));
        heading.setForeground(textDark);
        card.add(heading, BorderLayout.NORTH);
        chart.setPreferredSize(new Dimension(300, 170));
        card.add(chart, BorderLayout.CENTER);
        return card;
    }
    // Loads dashboard values in the background and updates the screen when the query finishes.
    public void loadRealData() {
        if (dashboardWorker != null && !dashboardWorker.isDone()) {
            dashboardRefreshPending = true;
            return;
        }

        tableModel.setRowCount(0);
        monthlyRevLbl.setText("Loading...");
        lifetimeRevLbl.setText("Loading...");
        totalInstitutionsLbl.setText("...");
        activeDefaultersLbl.setText("...");
        pendingDisconnectsLbl.setText("...");

        SwingWorker<DashboardData, Void> worker = new SwingWorker<>() {
            @Override
            // Runs slow database work away from Swing UI thread.
            protected DashboardData doInBackground() throws Exception {
                // Keep JDBC work off the event dispatch thread.
                InstitutionDAO dao = new InstitutionDAO();
                dao.runAutomatedBillingEngine();

                int activeCount = dao.getStatusCount("ACTIVE");
                double revenue = dao.getMonthlyRevenue();
                int defaulters = dao.getStatusCount("OVERDUE");
                int disconnected = dao.getStatusCount("DISCONNECTED");
                double lifetimeRev = dao.getTotalLifetimeRevenue();
                List<Object[]> revenueHistory = dao.getMonthlyRevenueHistory();

                Vector<Object[]> rows = new Vector<>(dao.getRecentRegistrations());

                return new DashboardData(activeCount, revenue, defaulters, disconnected, lifetimeRev, rows, revenueHistory);
            }

            @Override
            // Reads the finished background result and updates Swing components on the UI thread.
            protected void done() {
                try {
                    DashboardData data = get();

                    totalInstitutionsLbl.setText(String.valueOf(data.activeCount));
                    monthlyRevLbl.setText(String.format("KSh %,.0f", data.revenue));
                    activeDefaultersLbl.setText(String.valueOf(data.defaulters));
                    pendingDisconnectsLbl.setText(String.valueOf(data.disconnected));
                    lifetimeRevLbl.setText(String.format("KSh %,.0f", data.lifetimeRev));

                    for (Object[] row : data.rows) {
                        tableModel.addRow(row);
                    }
                    monthlyRevenueChart.setData(data.revenueHistory);
                    institutionStatusChart.setCounts(data.activeCount, data.defaulters, data.disconnected);

                } catch (Exception e) {
                    System.err.println("Error loading dashboard data: " + e.getMessage());
                } finally {
                    dashboardWorker = null;
                    if (dashboardRefreshPending) {
                        dashboardRefreshPending = false;
                        loadRealData();
                    }
                }
            }
        };

        dashboardWorker = worker;
        worker.execute();
    }

    /** Bundles one dashboard refresh so the event thread can update all views together. */
    private static class DashboardData {
        int activeCount;
        double revenue;
        int defaulters;
        int disconnected;
        double lifetimeRev;
        Vector<Object[]> rows;
        List<Object[]> revenueHistory;

        // Performs the DashboardData task using the supplied values.
        public DashboardData(int activeCount, double revenue, int defaulters, int disconnected, double lifetimeRev, Vector<Object[]> rows, List<Object[]> revenueHistory) {
            this.activeCount = activeCount;
            this.revenue = revenue;
            this.defaulters = defaulters;
            this.disconnected = disconnected;
            this.lifetimeRev = lifetimeRev;
            this.rows = rows;
            this.revenueHistory = revenueHistory;
        }
    }

    private final class MonthlyRevenueChart extends JPanel {
        private List<Object[]> data = List.of();

        MonthlyRevenueChart() { setOpaque(false); }

        void setData(List<Object[]> data) {
            this.data = data;
            repaint();
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int left = 48, right = 10, top = 8, bottom = 28;
            int chartWidth = getWidth() - left - right;
            int chartHeight = getHeight() - top - bottom;
            if (chartWidth <= 0 || chartHeight <= 0) { g.dispose(); return; }
            if (data.isEmpty()) {
                drawEmptyMessage(g, "No payment history available");
                g.dispose();
                return;
            }
            double max = 0;
            for (Object[] point : data) max = Math.max(max, ((Number) point[1]).doubleValue());
            if (max <= 0) max = 1;
            g.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            for (int tick = 0; tick <= 3; tick++) {
                int y = top + chartHeight - tick * chartHeight / 3;
                g.setColor(borderLight);
                g.drawLine(left, y, left + chartWidth, y);
                g.setColor(textMuted);
                g.drawString(String.format("%.0f", max * tick / 3), 0, y + 4);
            }
            int slot = chartWidth / data.size();
            int barWidth = Math.max(8, Math.min(34, slot - 12));
            for (int i = 0; i < data.size(); i++) {
                Object[] point = data.get(i);
                double value = ((Number) point[1]).doubleValue();
                int height = (int) Math.round(chartHeight * value / max);
                int x = left + i * slot + (slot - barWidth) / 2;
                int y = top + chartHeight - height;
                g.setColor(primaryAccent);
                g.fillRoundRect(x, y, barWidth, height, 6, 6);
                g.setColor(textMuted);
                String label = String.valueOf(point[0]);
                FontMetrics fm = g.getFontMetrics();
                g.drawString(label, x + (barWidth - fm.stringWidth(label)) / 2, top + chartHeight + 16);
            }
            g.dispose();
        }
    }

    private final class InstitutionStatusChart extends JPanel {
        private final String[] labels = {"Active", "Overdue", "Disconnected"};
        private final Color[] colors = {successGreen, warningOrange, dangerRed};
        private int[] counts = {0, 0, 0};

        InstitutionStatusChart() { setOpaque(false); }

        void setCounts(int active, int overdue, int disconnected) {
            counts = new int[]{active, overdue, disconnected};
            repaint();
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int total = counts[0] + counts[1] + counts[2];
            if (total == 0) {
                drawEmptyMessage(g, "No institution status data");
                g.dispose();
                return;
            }
            int diameter = Math.min(125, getHeight() - 16);
            int x = 8, y = (getHeight() - diameter) / 2;
            double start = 0;
            for (int i = 0; i < counts.length; i++) {
                if (counts[i] == 0) continue;
                double extent = 360.0 * counts[i] / total;
                g.setColor(colors[i]);
                g.fill(new Arc2D.Double(x, y, diameter, diameter, start, extent, Arc2D.PIE));
                start += extent;
            }
            int legendX = x + diameter + 18;
            int legendY = Math.max(25, (getHeight() - 3 * 25) / 2);
            g.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            for (int i = 0; i < counts.length; i++) {
                int yy = legendY + i * 25;
                g.setColor(colors[i]);
                g.fill(new Ellipse2D.Double(legendX, yy - 9, 10, 10));
                g.setColor(textDark);
                g.drawString(labels[i] + "  " + counts[i], legendX + 16, yy);
            }
            g.dispose();
        }
    }

    // Draws a message in the chart area when there is no data to display.
    private void drawEmptyMessage(Graphics2D g, String message) {
        g.setColor(textMuted);
        g.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(message, Math.max(0, (getWidth() - fm.stringWidth(message)) / 2), getHeight() / 2);
    }
}
