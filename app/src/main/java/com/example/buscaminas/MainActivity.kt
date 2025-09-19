package com.example.buscaminas

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    // Configuraciones de dificultad
    enum class Difficulty(val rows: Int, val cols: Int, val mines: Int) {
        EASY(10, 10, 15),
        MEDIUM(18, 18, 55)
    }

    // Estado de cada celda
    enum class CellState {
        HIDDEN, REVEALED, FLAGGED
    }

    private lateinit var gameGrid: GridLayout
    private lateinit var mineCountText: TextView
    private lateinit var resetButton: Button
    private lateinit var difficultySpinner: Spinner

    private var currentDifficulty = Difficulty.EASY
    private var gameBoard: Array<Array<Boolean>> = arrayOf()
    private var cellStates: Array<Array<CellState>> = arrayOf()
    private var adjacentMines: Array<Array<Int>> = arrayOf()
    private var gameButtons: Array<Array<Button?>> = arrayOf()
    private var gameEnded = false
    private var revealedCells = 0
    private var flagCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        setupDifficultySpinner()
        startNewGame()
    }

    private fun initViews() {
        gameGrid = findViewById(R.id.gameGrid)
        mineCountText = findViewById(R.id.mineCountText)
        resetButton = findViewById(R.id.resetButton)
        difficultySpinner = findViewById(R.id.difficultySpinner)

        resetButton.setOnClickListener { startNewGame() }
    }

    private fun setupDifficultySpinner() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            arrayOf("Fácil (10x10, 15 minas)", "Difícil (18x18, 55 minas)")
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        difficultySpinner.adapter = adapter

        difficultySpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                currentDifficulty = when (position) {
                    0 -> Difficulty.EASY
                    1 -> Difficulty.MEDIUM
                    else -> Difficulty.EASY
                }
                startNewGame()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun startNewGame() {
        gameEnded = false
        revealedCells = 0
        flagCount = 0

        initializeGameBoard()
        setupGridLayout()
        createButtons()
        updateMineCountDisplay()
    }

    private fun initializeGameBoard() {
        val rows = currentDifficulty.rows
        val cols = currentDifficulty.cols

        gameBoard = Array(rows) { Array(cols) { false } }
        cellStates = Array(rows) { Array(cols) { CellState.HIDDEN } }
        adjacentMines = Array(rows) { Array(cols) { 0 } }
        gameButtons = Array(rows) { arrayOfNulls<Button>(cols) }

        placeMines()
        calculateAdjacentMines()
    }

    private fun setupGridLayout() {
        gameGrid.removeAllViews()
        gameGrid.columnCount = currentDifficulty.cols
        gameGrid.rowCount = currentDifficulty.rows
    }

    private fun createButtons() {
        for (row in 0 until currentDifficulty.rows) {
            for (col in 0 until currentDifficulty.cols) {
                val button = Button(this).apply {
                    val buttonSize = calculateButtonSize()
                    layoutParams = GridLayout.LayoutParams().apply {
                        width = buttonSize
                        height = buttonSize
                        setMargins(1, 1, 1, 1)
                    }

                    setBackgroundColor(Color.parseColor("#E0E0E0"))
                    text = ""

                    // Ajustar tamaño de texto basado en el tamaño del botón
                    val textSize = when {
                        buttonSize >= (70 * resources.displayMetrics.density).toInt() -> 16f
                        buttonSize >= (60 * resources.displayMetrics.density).toInt() -> 14f
                        else -> 12f
                    }
                    setTextSize(textSize)
                    setTextColor(Color.BLACK)

                    setOnClickListener { onCellClick(row, col) }
                    setOnLongClickListener {
                        onCellLongClick(row, col)
                        true
                    }
                }

                gameButtons[row][col] = button
                gameGrid.addView(button)
            }
        }
    }

    private fun calculateButtonSize(): Int {
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels

        // Padding y márgenes totales (header, footer, márgenes)
        val totalVerticalPadding = 400 // Aproximado para header y footer
        val totalHorizontalPadding = 80 // Márgenes laterales

        // Espacio disponible para el grid
        val availableWidth = screenWidth - totalHorizontalPadding
        val availableHeight = screenHeight - totalVerticalPadding

        // Calcular tamaño basado en las dimensiones del grid
        val buttonWidthByScreen = availableWidth / currentDifficulty.cols
        val buttonHeightByScreen = availableHeight / currentDifficulty.rows

        // Tomar el menor para mantener cuadrados y que quepa en pantalla
        val maxButtonSize = minOf(buttonWidthByScreen, buttonHeightByScreen)

        // Definir tamaños mínimos y máximos para usabilidad
        val minButtonSize = (48 * resources.displayMetrics.density).toInt() // 48dp mínimo
        val maxButtonSizeLimit = (80 * resources.displayMetrics.density).toInt() // 80dp máximo

        // Aplicar límites
        return when {
            maxButtonSize < minButtonSize -> minButtonSize
            maxButtonSize > maxButtonSizeLimit -> maxButtonSizeLimit
            else -> maxButtonSize
        }
    }

    private fun placeMines() {
        var minesPlaced = 0
        while (minesPlaced < currentDifficulty.mines) {
            val row = (0 until currentDifficulty.rows).random()
            val col = (0 until currentDifficulty.cols).random()

            if (!gameBoard[row][col]) {
                gameBoard[row][col] = true
                minesPlaced++
            }
        }
    }

    private fun calculateAdjacentMines() {
        for (row in 0 until currentDifficulty.rows) {
            for (col in 0 until currentDifficulty.cols) {
                if (!gameBoard[row][col]) {
                    adjacentMines[row][col] = countAdjacentMines(row, col)
                }
            }
        }
    }

    private fun countAdjacentMines(row: Int, col: Int): Int {
        var count = 0
        for (i in -1..1) {
            for (j in -1..1) {
                if (i == 0 && j == 0) continue
                val newRow = row + i
                val newCol = col + j
                if (isValidCell(newRow, newCol) && gameBoard[newRow][newCol]) {
                    count++
                }
            }
        }
        return count
    }

    private fun isValidCell(row: Int, col: Int): Boolean {
        return row in 0 until currentDifficulty.rows && col in 0 until currentDifficulty.cols
    }

    private fun onCellClick(row: Int, col: Int) {
        if (gameEnded || cellStates[row][col] != CellState.HIDDEN) return

        if (gameBoard[row][col]) {
            // ¡Mina encontrada!
            revealMine(row, col)
            gameOver(false)
        } else {
            revealCell(row, col)
            if (revealedCells == currentDifficulty.rows * currentDifficulty.cols - currentDifficulty.mines) {
                gameOver(true)
            }
        }
    }

    private fun onCellLongClick(row: Int, col: Int) {
        if (gameEnded || cellStates[row][col] == CellState.REVEALED) return

        val button = gameButtons[row][col] ?: return

        when (cellStates[row][col]) {
            CellState.HIDDEN -> {
                cellStates[row][col] = CellState.FLAGGED
                button.text = "🚩"
                button.setTextColor(Color.RED)
                flagCount++
            }
            CellState.FLAGGED -> {
                cellStates[row][col] = CellState.HIDDEN
                button.text = ""
                flagCount--
            }
            else -> return
        }

        updateMineCountDisplay()
    }

    private fun revealCell(row: Int, col: Int) {
        if (!isValidCell(row, col) || cellStates[row][col] != CellState.HIDDEN) return

        cellStates[row][col] = CellState.REVEALED
        revealedCells++

        val button = gameButtons[row][col] ?: return
        button.setBackgroundColor(Color.parseColor("#F5F5F5"))

        if (adjacentMines[row][col] > 0) {
            button.text = adjacentMines[row][col].toString()
            button.setTextColor(getNumberColor(adjacentMines[row][col]))
        } else {
            // Revelar celdas adyacentes si no hay minas cerca
            for (i in -1..1) {
                for (j in -1..1) {
                    revealCell(row + i, col + j)
                }
            }
        }
    }

    private fun revealMine(row: Int, col: Int) {
        val button = gameButtons[row][col] ?: return
        button.text = "💣"
        button.setBackgroundColor(Color.RED)
    }

    private fun getNumberColor(number: Int): Int {
        return when (number) {
            1 -> Color.BLUE
            2 -> Color.GREEN
            3 -> Color.RED
            4 -> Color.parseColor("#800080") // Purple
            5 -> Color.parseColor("#800000") // Maroon
            6 -> Color.parseColor("#008080") // Teal
            7 -> Color.BLACK
            8 -> Color.parseColor("#808080") // Gray
            else -> Color.BLACK
        }
    }

    private fun gameOver(won: Boolean) {
        gameEnded = true

        if (!won) {
            // Revelar todas las minas
            for (row in 0 until currentDifficulty.rows) {
                for (col in 0 until currentDifficulty.cols) {
                    if (gameBoard[row][col] && cellStates[row][col] != CellState.FLAGGED) {
                        val button = gameButtons[row][col] ?: continue
                        button.text = "💣"
                        button.setBackgroundColor(Color.parseColor("#FFCCCB"))
                    }
                }
            }
        }

        val message = if (won) "¡Felicidades! Has ganado" else "Game Over"
        AlertDialog.Builder(this)
            .setTitle(if (won) "Victoria" else "Derrota")
            .setMessage(message)
            .setPositiveButton("Nuevo Juego") { _, _ -> startNewGame() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun updateMineCountDisplay() {
        val remainingMines = currentDifficulty.mines - flagCount
        mineCountText.text = "Minas: $remainingMines"
    }
}