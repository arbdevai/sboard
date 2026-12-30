package com.sahalos.sboard.core

import com.sahalos.sboard.model.KeyModel
import com.sahalos.sboard.model.KeyType

object KeyLayoutProvider {

    fun getQwertyRows(isShifted: Boolean = false, hasDedicatedNumberRow: Boolean = false): List<List<KeyModel>> {
        // When a dedicated number row is shown, the qwertyuiop row carries
        // the special characters as long-press secondaries (! @ # $ % ^ & * ( ));
        // without the number row it carries the digits 1-0 instead.
        val row1 = listOf(
            KeyModel('q'.code, if (isShifted) "Q" else "q", if (hasDedicatedNumberRow) "!" else "1", 1.0f),
            KeyModel('w'.code, if (isShifted) "W" else "w", if (hasDedicatedNumberRow) "@" else "2", 1.0f),
            KeyModel('e'.code, if (isShifted) "E" else "e", if (hasDedicatedNumberRow) "#" else "3", 1.0f),
            KeyModel('r'.code, if (isShifted) "R" else "r", if (hasDedicatedNumberRow) "$" else "4", 1.0f),
            KeyModel('t'.code, if (isShifted) "T" else "t", if (hasDedicatedNumberRow) "%" else "5", 1.0f),
            KeyModel('y'.code, if (isShifted) "Y" else "y", if (hasDedicatedNumberRow) "^" else "6", 1.0f),
            KeyModel('u'.code, if (isShifted) "U" else "u", if (hasDedicatedNumberRow) "&" else "7", 1.0f),
            KeyModel('i'.code, if (isShifted) "I" else "i", if (hasDedicatedNumberRow) "*" else "8", 1.0f),
            KeyModel('o'.code, if (isShifted) "O" else "o", if (hasDedicatedNumberRow) "(" else "9", 1.0f),
            KeyModel('p'.code, if (isShifted) "P" else "p", if (hasDedicatedNumberRow) ")" else "0", 1.0f)
        )

        val row2 = listOf(
            KeyModel(-10, "", null, 0.5f, KeyType.SPACER),
            KeyModel('a'.code, if (isShifted) "A" else "a", if (hasDedicatedNumberRow) "[" else "@", 1.0f),
            KeyModel('s'.code, if (isShifted) "S" else "s", if (hasDedicatedNumberRow) "]" else "#", 1.0f),
            KeyModel('d'.code, if (isShifted) "D" else "d", if (hasDedicatedNumberRow) "{" else "$", 1.0f),
            KeyModel('f'.code, if (isShifted) "F" else "f", if (hasDedicatedNumberRow) "}" else "%", 1.0f),
            KeyModel('g'.code, if (isShifted) "G" else "g", if (hasDedicatedNumberRow) "\\" else "&", 1.0f),
            KeyModel('h'.code, if (isShifted) "H" else "h", if (hasDedicatedNumberRow) "|" else "*", 1.0f),
            KeyModel('j'.code, if (isShifted) "J" else "j", "-", 1.0f),
            KeyModel('k'.code, if (isShifted) "K" else "k", "+", 1.0f),
            KeyModel('l'.code, if (isShifted) "L" else "l", "/", 1.0f),
            KeyModel(-11, "", null, 0.5f, KeyType.SPACER)
        )

        val row3 = listOf(
            KeyModel(-1, "SHIFT", null, 1.3f, KeyType.SHIFT),
            KeyModel('z'.code, if (isShifted) "Z" else "z", "_", 1.0f),
            KeyModel('x'.code, if (isShifted) "X" else "x", "\"", 1.0f),
            KeyModel('c'.code, if (isShifted) "C" else "c", "'", 1.0f),
            KeyModel('v'.code, if (isShifted) "V" else "v", ":", 1.0f),
            KeyModel('b'.code, if (isShifted) "B" else "b", ";", 1.0f),
            KeyModel('n'.code, if (isShifted) "N" else "n", "!", 1.0f),
            KeyModel('m'.code, if (isShifted) "M" else "m", "?", 1.0f),
            KeyModel(-2, "DEL", null, 1.3f, KeyType.BACKSPACE)
        )

        val row4 = listOf(
            KeyModel(-3, "?123", null, 1.3f, KeyType.SYM),
            KeyModel(-20, "EMOJI", null, 1.0f, KeyType.EMOJI),
            KeyModel(if (isShifted) '<'.code else ','.code, if (isShifted) "<" else ",", if (isShifted) "," else "<", 1.0f),
            KeyModel(32, "SPACE", null, 4.3f, KeyType.SPACE),
            KeyModel(if (isShifted) '>'.code else '.'.code, if (isShifted) ">" else ".", if (isShifted) "." else ">", 1.0f),
            KeyModel(-6, "ENTER", null, 1.4f, KeyType.ACTION)
        )

        return listOf(row1, row2, row3, row4)
    }

    fun getSymbolsRows(): List<List<KeyModel>> {
        val row1 = listOf(
            KeyModel('1'.code, "1", "~", 1.0f),
            KeyModel('2'.code, "2", "`", 1.0f),
            KeyModel('3'.code, "3", "|", 1.0f),
            KeyModel('4'.code, "4", "•", 1.0f),
            KeyModel('5'.code, "5", "√", 1.0f),
            KeyModel('6'.code, "6", "π", 1.0f),
            KeyModel('7'.code, "7", "÷", 1.0f),
            KeyModel('8'.code, "8", "×", 1.0f),
            KeyModel('9'.code, "9", "¶", 1.0f),
            KeyModel('0'.code, "0", "°", 1.0f)
        )

        val row2 = listOf(
            KeyModel('@'.code, "@", null, 1.0f),
            KeyModel('#'.code, "#", null, 1.0f),
            KeyModel('$'.code, "$", "€", 1.0f),
            KeyModel('%'.code, "%", "¥", 1.0f),
            KeyModel('&'.code, "&", null, 1.0f),
            KeyModel('-'.code, "-", null, 1.0f),
            KeyModel('='.code, "=", null, 1.0f),
            KeyModel('+'.code, "+", "±", 1.0f),
            KeyModel('('.code, "(", "[", 1.0f),
            KeyModel(')'.code, ")", "]", 1.0f),
            KeyModel('/'.code, "/", "\\", 1.0f)
        )

        val row3 = listOf(
            KeyModel(-8, "=\\<", null, 1.3f, KeyType.SYM_PAGE_2),
            KeyModel('*'.code, "*", "^", 1.0f),
            KeyModel('"'.code, "\"", "«", 1.0f),
            KeyModel('\''.code, "'", "»", 1.0f),
            KeyModel(':'.code, ":", null, 1.0f),
            KeyModel(';'.code, ";", null, 1.0f),
            KeyModel('!'.code, "!", "¡", 1.0f),
            KeyModel('?'.code, "?", "¿", 1.0f),
            KeyModel(-2, "DEL", null, 1.7f, KeyType.BACKSPACE)
        )

        val row4 = listOf(
            KeyModel(-7, "ABC", null, 1.3f, KeyType.SYM),
            KeyModel(-20, "EMOJI", null, 1.0f, KeyType.EMOJI),
            KeyModel('_'.code, "_", null, 1.0f),
            KeyModel(32, "SPACE", null, 4.3f, KeyType.SPACE),
            KeyModel('.'.code, ".", null, 1.0f),
            KeyModel(-6, "ENTER", null, 1.4f, KeyType.ACTION)
        )

        return listOf(row1, row2, row3, row4)
    }

    fun getSymbolsPage2Rows(): List<List<KeyModel>> {
        val row1 = listOf(
            KeyModel('~'.code, "~", null, 1.0f),
            KeyModel('\\'.code, "\\", null, 1.0f),
            KeyModel('|'.code, "|", null, 1.0f),
            KeyModel('<'.code, "<", null, 1.0f),
            KeyModel('>'.code, ">", null, 1.0f),
            KeyModel('{'.code, "{", null, 1.0f),
            KeyModel('}'.code, "}", null, 1.0f),
            KeyModel('['.code, "[", null, 1.0f),
            KeyModel(']'.code, "]", null, 1.0f),
            KeyModel('^'.code, "^", null, 1.0f)
        )

        val row2 = listOf(
            KeyModel('°'.code, "°", null, 1.0f),
            KeyModel('•'.code, "•", null, 1.0f),
            KeyModel('§'.code, "§", null, 1.0f),
            KeyModel('€'.code, "€", null, 1.0f),
            KeyModel('£'.code, "£", null, 1.0f),
            KeyModel('¥'.code, "¥", null, 1.0f),
            KeyModel('¢'.code, "¢", null, 1.0f),
            KeyModel('₹'.code, "₹", null, 1.0f),
            KeyModel('±'.code, "±", null, 1.0f),
            KeyModel('≠'.code, "≠", null, 1.0f)
        )

        val row3 = listOf(
            KeyModel(-3, "?123", null, 1.3f, KeyType.SYM_PAGE_2),
            KeyModel('÷'.code, "÷", null, 0.875f),
            KeyModel('×'.code, "×", null, 0.875f),
            KeyModel('¶'.code, "¶", null, 0.875f),
            KeyModel('©'.code, "©", null, 0.875f),
            KeyModel('®'.code, "®", null, 0.875f),
            KeyModel('™'.code, "™", null, 0.875f),
            KeyModel('¿'.code, "¿", null, 0.875f),
            KeyModel('¡'.code, "¡", null, 0.875f),
            KeyModel(-2, "DEL", null, 1.7f, KeyType.BACKSPACE)
        )

        val row4 = listOf(
            KeyModel(-7, "ABC", null, 1.3f, KeyType.SYM),
            KeyModel(-20, "EMOJI", null, 1.0f, KeyType.EMOJI),
            KeyModel('`'.code, "`", null, 1.0f),
            KeyModel(32, "SPACE", null, 4.3f, KeyType.SPACE),
            KeyModel('.'.code, ".", null, 1.0f),
            KeyModel(-6, "ENTER", null, 1.4f, KeyType.ACTION)
        )

        return listOf(row1, row2, row3, row4)
    }

    fun getTerminalNavRow(): List<KeyModel> {
        return listOf(
            KeyModel(111, "ESC", null, 1.05f),          // KeyEvent.KEYCODE_ESCAPE
            KeyModel(61, "TAB", null, 1.05f),           // KeyEvent.KEYCODE_TAB
            KeyModel(-30, "ALT", null, 1.05f),          // Toggle Alt Modifier
            KeyModel(21, "←", null, 0.95f),             // KeyEvent.KEYCODE_DPAD_LEFT
            KeyModel(20, "↓", null, 0.95f),             // KeyEvent.KEYCODE_DPAD_DOWN
            KeyModel(19, "↑", null, 0.95f),             // KeyEvent.KEYCODE_DPAD_UP
            KeyModel(22, "→", null, 0.95f),             // KeyEvent.KEYCODE_DPAD_RIGHT
            KeyModel(122, "HOME", null, 1.1f),          // KeyEvent.KEYCODE_MOVE_HOME
            KeyModel(123, "END", null, 1.0f),           // KeyEvent.KEYCODE_MOVE_END
            KeyModel(92, "PGUP", null, 1.1f),           // KeyEvent.KEYCODE_PAGE_UP
            KeyModel(93, "PGDN", null, 1.1f),           // KeyEvent.KEYCODE_PAGE_DOWN
            KeyModel(112, "DEL", null, 1.0f)            // KeyEvent.KEYCODE_FORWARD_DEL
        )
    }

    fun getFunctionKeysRow(): List<KeyModel> {
        return (1..12).map { fIndex ->
            KeyModel(
                code = 130 + fIndex, // KeyEvent.KEYCODE_F1 is 131
                primaryLabel = "F$fIndex",
                weight = 1.0f,
                type = KeyType.CHARACTER
            )
        }
    }

    // Dedicated number row: ketuk = angka normal. Simbol tekan lama
    // pindah ke baris qwertyuiop (lihat getQwertyRows). Sejak v1.0.62
    // (opsi A) tekan lama tombol baris ini meng-commit angka kecil
    // superscript bila saklar Angka Tekan Lama Kecil menyala; saklar
    // mati = secondaryLabel null, tekan lama tidak menghasilkan apa-apa.
    fun getNumberRow(smallLongPressDigitsEnabled: Boolean = true): List<KeyModel> {
        return listOf('1', '2', '3', '4', '5', '6', '7', '8', '9', '0').map { num ->
            KeyModel(
                num.code,
                num.toString(),
                LongPressDigit.numberRowSecondary(
                    num.toString(),
                    smallLongPressDigitsEnabled
                ),
                1.0f
            )
        }
    }

    fun getNumberPadRows(isDecimal: Boolean = true, isSigned: Boolean = false): List<List<KeyModel>> {
        val row1 = listOf(
            KeyModel('1'.code, "1", null, 1.0f),
            KeyModel('2'.code, "2", null, 1.0f),
            KeyModel('3'.code, "3", null, 1.0f),
            KeyModel(-2, "DEL", null, 1.0f, KeyType.BACKSPACE)
        )
        val row2 = listOf(
            KeyModel('4'.code, "4", null, 1.0f),
            KeyModel('5'.code, "5", null, 1.0f),
            KeyModel('6'.code, "6", null, 1.0f),
            KeyModel(if (isSigned) '-'.code else ':'.code, if (isSigned) "-" else ":", null, 1.0f)
        )
        val row3 = listOf(
            KeyModel('7'.code, "7", null, 1.0f),
            KeyModel('8'.code, "8", null, 1.0f),
            KeyModel('9'.code, "9", null, 1.0f),
            KeyModel(if (isDecimal) '.'.code else ','.code, if (isDecimal) "." else ",", null, 1.0f)
        )
        val row4 = listOf(
            KeyModel(-3, "ABC", null, 1.0f, KeyType.SYM),
            KeyModel('0'.code, "0", null, 1.0f),
            KeyModel(32, "SPACE", null, 1.0f, KeyType.SPACE),
            KeyModel(-6, "ENTER", null, 1.0f, KeyType.ACTION)
        )
        return listOf(row1, row2, row3, row4)
    }

    fun getPhonePadRows(): List<List<KeyModel>> {
        val row1 = listOf(
            KeyModel('1'.code, "1", null, 1.0f),
            KeyModel('2'.code, "2", null, 1.0f),
            KeyModel('3'.code, "3", null, 1.0f),
            KeyModel(-2, "DEL", null, 1.0f, KeyType.BACKSPACE)
        )
        val row2 = listOf(
            KeyModel('4'.code, "4", null, 1.0f),
            KeyModel('5'.code, "5", null, 1.0f),
            KeyModel('6'.code, "6", null, 1.0f),
            KeyModel('+'.code, "+", null, 1.0f)
        )
        val row3 = listOf(
            KeyModel('7'.code, "7", null, 1.0f),
            KeyModel('8'.code, "8", null, 1.0f),
            KeyModel('9'.code, "9", null, 1.0f),
            KeyModel('*'.code, "*", null, 1.0f)
        )
        val row4 = listOf(
            KeyModel(-3, "ABC", null, 1.0f, KeyType.SYM),
            KeyModel('0'.code, "0", null, 1.0f),
            KeyModel('#'.code, "#", null, 1.0f),
            KeyModel(-6, "ENTER", null, 1.0f, KeyType.ACTION)
        )
        return listOf(row1, row2, row3, row4)
    }
}
