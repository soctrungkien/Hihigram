package tw.nekomimi.nekogram.utils;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import java.util.LinkedList;

/**
 * Lightweight Undo/Redo history helper for EditText.
 */
public class UndoRedoHelper {

    private static final int MAX_HISTORY = 50;

    private final EditText editText;
    private final LinkedList<String> undoStack = new LinkedList<>();
    private final LinkedList<String> redoStack = new LinkedList<>();
    private boolean isInternalChange = false;
    private String lastText = "";

    public UndoRedoHelper(EditText editText) {
        this.editText = editText;
        this.lastText = editText.getText() != null ? editText.getText().toString() : "";
        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (isInternalChange) {
                    return;
                }
                String current = s != null ? s.toString() : "";
                if (!current.equals(lastText)) {
                    undoStack.push(lastText);
                    if (undoStack.size() > MAX_HISTORY) {
                        undoStack.removeLast();
                    }
                    redoStack.clear();
                    lastText = current;
                }
            }
        });
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public void undo() {
        if (undoStack.isEmpty()) {
            return;
        }
        isInternalChange = true;
        String current = editText.getText() != null ? editText.getText().toString() : "";
        redoStack.push(current);
        String previous = undoStack.pop();
        lastText = previous;
        editText.setText(previous);
        editText.setSelection(previous.length());
        isInternalChange = false;
    }

    public void redo() {
        if (redoStack.isEmpty()) {
            return;
        }
        isInternalChange = true;
        String current = editText.getText() != null ? editText.getText().toString() : "";
        undoStack.push(current);
        String next = redoStack.pop();
        lastText = next;
        editText.setText(next);
        editText.setSelection(next.length());
        isInternalChange = false;
    }

    public void clearHistory() {
        undoStack.clear();
        redoStack.clear();
        lastText = editText.getText() != null ? editText.getText().toString() : "";
    }
}
