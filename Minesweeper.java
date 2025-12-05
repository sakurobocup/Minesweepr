import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import javax.swing.border.*;  // BevelBorder, EmptyBorder 用

// ==== Model ==== //
class Cell {
    boolean mine;
    boolean revealed;
    boolean flagged;
    int neighborMines;
}

interface BoardModelListener {
    void modelChanged();
    void gameOver(boolean win);
}

class BoardModel {
    private int rows;
    private int cols;
    private int mineCount;
    private Cell[][] cells;
    private boolean gameOver;

    // ★ 最初のクリックまで地雷を置かないフラグ
    private boolean minesPlaced = false;

    private java.util.List<BoardModelListener> listeners = new ArrayList<>();

    public BoardModel(int rows, int cols, int mineCount) {
        this.rows = rows;
        this.cols = cols;
        this.mineCount = mineCount;
        this.cells = new Cell[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                cells[r][c] = new Cell();
            }
        }
        this.gameOver = false;
        // ★ ここではまだ地雷を置かない（minesPlaced = false のまま）
    }

    public void addListener(BoardModelListener l) {
        listeners.add(l);
    }

    private void notifyModelChanged() {
        for (BoardModelListener l : listeners) {
            l.modelChanged();
        }
    }

    private void notifyGameOver(boolean win) {
        for (BoardModelListener l : listeners) {
            l.gameOver(win);
        }
    }

    public int getRows() { return rows; }
    public int getCols() { return cols; }
    public Cell getCell(int r, int c) { return cells[r][c]; }

    // ★ safeR, safeC には地雷を置かないバージョン
    private void placeMines(int safeR, int safeC) {
        Random rand = new Random();
        int placed = 0;
        while (placed < mineCount) {
            int r = rand.nextInt(rows);
            int c = rand.nextInt(cols);

            // 最初に開いたマスには置かない
            if ((r == safeR && c == safeC) || cells[r][c].mine) {
                continue;
            }
            cells[r][c].mine = true;
            placed++;
        }
    }

    private void countNeighbors() {
        int[] dr = {-1, -1, -1, 0, 0, 1, 1, 1};
        int[] dc = {-1,  0,  1,-1, 1,-1, 0, 1};
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int count = 0;
                for (int i = 0; i < 8; i++) {
                    int nr = r + dr[i];
                    int nc = c + dc[i];
                    if (inBounds(nr, nc) && cells[nr][nc].mine) {
                        count++;
                    }
                }
                cells[r][c].neighborMines = count;
            }
        }
    }

    private boolean inBounds(int r, int c) {
        return r >= 0 && r < rows && c >= 0 && c < cols;
    }

    public void toggleFlag(int r, int c) {
        if (gameOver) return;
        Cell cell = cells[r][c];
        if (cell.revealed) return;
        cell.flagged = !cell.flagged;
        notifyModelChanged();
    }

    public void reveal(int r, int c) {
        if (gameOver) return;
        if (!inBounds(r, c)) return;

        if (!minesPlaced) {
            placeMines(r, c);
            countNeighbors();
            minesPlaced = true;
        }

        Cell cell = cells[r][c];
        if (cell.revealed || cell.flagged) return;

        cell.revealed = true;

        if (cell.mine) {
            gameOver = true;
            // 全地雷表示
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < cols; j++) {
                    if (cells[i][j].mine) {
                        cells[i][j].revealed = true;
                    }
                }
            }
            notifyModelChanged();
            notifyGameOver(false);
            return;
        }

        if (cell.neighborMines == 0) {
            floodReveal(r, c);
        }

        notifyModelChanged();

        if (checkWin()) {
            gameOver = true;
            notifyGameOver(true);
        }
    }

    private void floodReveal(int r, int c) {
        int[] dr = {-1, -1, -1, 0, 0, 1, 1, 1};
        int[] dc = {-1,  0,  1,-1, 1,-1, 0, 1};
        Queue<int[]> q = new ArrayDeque<>();
        q.add(new int[]{r, c});

        while (!q.isEmpty()) {
            int[] cur = q.remove();
            int cr = cur[0];
            int cc = cur[1];
            for (int i = 0; i < 8; i++) {
                int nr = cr + dr[i];
                int nc = cc + dc[i];
                if (!inBounds(nr, nc)) continue;
                Cell neighbor = cells[nr][nc];
                if (neighbor.revealed || neighbor.flagged || neighbor.mine) continue;
                neighbor.revealed = true;
                if (neighbor.neighborMines == 0) {
                    q.add(new int[]{nr, nc});
                }
            }
        }
    }

    private boolean checkWin() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Cell cell = cells[r][c];
                if (!cell.mine && !cell.revealed) {
                    return false;
                }
            }
        }
        return true;
    }

    public void reset() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                cells[r][c] = new Cell();
            }
        }
        gameOver = false;
        minesPlaced = false;   // ★ 次の1手目もまたセーフに
        notifyModelChanged();
    }
}

// ==== View ==== //
class BoardView extends JPanel implements BoardModelListener {
    private BoardModel model;
    private JButton[][] buttons;
    private Border raisedBorder = BorderFactory.createBevelBorder(BevelBorder.RAISED);
    private Border loweredBorder = BorderFactory.createBevelBorder(BevelBorder.LOWERED);

    public BoardView(BoardModel model) {
        this.model = model;
        int rows = model.getRows();
        int cols = model.getCols();

        setLayout(new GridLayout(rows, cols, 1, 1));
        setBorder(new EmptyBorder(10, 10, 10, 10));
        setBackground(new Color(0xB0B0B0));

        buttons = new JButton[rows][cols];
        Font cellFont = new Font("SansSerif", Font.BOLD, 18);

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                JButton btn = new JButton();
                btn.setMargin(new Insets(0, 0, 0, 0));
                btn.setFont(cellFont);
                btn.setFocusPainted(false);
                btn.setPreferredSize(new Dimension(36, 36));
                btn.setBorder(raisedBorder);
                btn.setBackground(new Color(0xC0C0C0));
                btn.setOpaque(true);
                btn.setContentAreaFilled(true);

                buttons[r][c] = btn;
                add(btn);
            }
        }
    }

    public JButton getButton(int r, int c) {
        return buttons[r][c];
    }

    @Override
    public void modelChanged() {
        int rows = model.getRows();
        int cols = model.getCols();

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Cell cell = model.getCell(r, c);
                JButton btn = buttons[r][c];

                if (!cell.revealed) {
                    btn.setEnabled(true);
                    btn.setBorder(raisedBorder);
                    btn.setBackground(new Color(0xC0C0C0));
                    btn.setText(cell.flagged ? "🚩" : "");
                    btn.setForeground(Color.BLACK);
                } else {
                    btn.setBorder(loweredBorder);
                    if (cell.mine) {
                        btn.setBackground(new Color(0xFF6666));
                        btn.setText("💣");
                        btn.setForeground(Color.BLACK);
                    } else {
                        btn.setBackground(new Color(0xE0E0E0));
                        if (cell.neighborMines > 0) {
                            btn.setText(Integer.toString(cell.neighborMines));
                            btn.setForeground(getNumberColor(cell.neighborMines));
                        } else {
                            btn.setText("");
                            btn.setForeground(Color.BLACK);
                        }
                    }
                }
            }
        }
    }

    private Color getNumberColor(int n) {
        switch (n) {
            case 1: return new Color(0x0000CC); // 青
            case 2: return new Color(0x008000); // 緑
            case 3: return new Color(0xCC0000); // 赤
            case 4: return new Color(0x000080); // 紺
            case 5: return new Color(0x800000); // 茶
            case 6: return new Color(0x008080); // シアン系
            case 7: return Color.BLACK;
            case 8: return Color.DARK_GRAY;
            default: return Color.BLACK;
        }
    }

    @Override
    public void gameOver(boolean win) {
        JOptionPane.showMessageDialog(this, win ? "You win!" : "Game over!");
    }
}

// ==== Controller ==== //
class BoardController {
    private BoardModel model;
    private BoardView view;

    public BoardController(BoardModel model, BoardView view) {
        this.model = model;
        this.view = view;
        model.addListener(view);
        wireEvents();
        model.reset();
    }

    private void wireEvents() {
        int rows = model.getRows();
        int cols = model.getCols();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                JButton btn = view.getButton(r, c);
                final int rr = r, cc = c;
                btn.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {

                        if (SwingUtilities.isRightMouseButton(e)) {
                            model.toggleFlag(rr, cc);
                            return;
                        }

                        if (SwingUtilities.isLeftMouseButton(e)) {
                            if (Minesweeper.flagMode) {
                                model.toggleFlag(rr, cc);
                            } else {
                                model.reveal(rr, cc);
                            }
                        }
                    }
                });
            }
        }
    }
}

// ==== Main ==== //
public class Minesweeper {
    static boolean flagMode = false; // フラッグモード ON/OFF

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> createAndShowGUI());
    }

    private static void createAndShowGUI() {
        try {
            UIManager.setLookAndFeel(
                UIManager.getSystemLookAndFeelClassName()
            );
        } catch (Exception e) {}

        int rows = 9, cols = 9, mines = 10;
        BoardModel model = new BoardModel(rows, cols, mines);
        BoardView view = new BoardView(model);
        new BoardController(model, view);

        JFrame frame = new JFrame("Minesweeper MVC");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JLabel titleLabel = new JLabel(" Minesweeper");
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 18));

        JButton resetButton = new JButton("⟳ Reset");
        resetButton.addActionListener(e -> model.reset());

        JToggleButton flagButton = new JToggleButton("Flag OFF");
        flagButton.addActionListener(e -> {
            flagMode = flagButton.isSelected();
            flagButton.setText(flagMode ? "Flag ON" : "Flag OFF");
        });

        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBorder(new EmptyBorder(5, 8, 5, 8));
        topBar.add(titleLabel, BorderLayout.WEST);

        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightPanel.add(flagButton);
        rightPanel.add(resetButton);
        topBar.add(rightPanel, BorderLayout.EAST);

        JPanel rootPanel = new JPanel(new BorderLayout());
        rootPanel.add(topBar, BorderLayout.NORTH);
        rootPanel.add(view, BorderLayout.CENTER);

        frame.getContentPane().add(rootPanel, BorderLayout.CENTER);

        frame.pack();
        frame.setResizable(false);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}


