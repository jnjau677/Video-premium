import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogClose
} from "@/components/ui/dialog";

interface KeyboardShortcutsProps {
  isOpen: boolean;
  onClose: () => void;
}

export function KeyboardShortcuts({ isOpen, onClose }: KeyboardShortcutsProps) {
  const shortcuts = [
    { action: "Play/Pause", key: "Space" },
    { action: "Forward 10s", key: "→" },
    { action: "Backward 10s", key: "←" },
    { action: "Volume Up", key: "↑" },
    { action: "Volume Down", key: "↓" },
    { action: "Mute", key: "M" },
    { action: "Fullscreen", key: "F" },
    { action: "Show/Hide Shortcuts", key: "?" },
  ];

  return (
    <Dialog open={isOpen} onOpenChange={onClose}>
      <DialogContent className="bg-primary border border-secondary rounded-lg p-6 max-w-lg w-full">
        <DialogHeader>
          <DialogTitle className="text-xl font-semibold">Keyboard Shortcuts</DialogTitle>
          <DialogClose className="text-gray-400 hover:text-white" />
        </DialogHeader>
        
        <div className="grid grid-cols-2 gap-4">
          {shortcuts.map((shortcut, index) => (
            <div key={index} className="col-span-1">
              <div className="flex justify-between mb-1">
                <span className="text-gray-300">{shortcut.action}</span>
                <kbd className="px-2 py-1 bg-secondary rounded text-xs">{shortcut.key}</kbd>
              </div>
            </div>
          ))}
        </div>
      </DialogContent>
    </Dialog>
  );
}
