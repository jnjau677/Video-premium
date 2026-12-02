import { useState, useRef, useCallback } from "react";

interface ProgressBarProps {
  currentTime: number;
  duration: number;
  progress: number;
  buffered: number;
  onSeek: (time: number) => void;
}

export function ProgressBar({ 
  currentTime, 
  duration, 
  progress, 
  buffered, 
  onSeek 
}: ProgressBarProps) {
  const [showPreview, setShowPreview] = useState(false);
  const [previewPosition, setPreviewPosition] = useState(0);
  const [previewTime, setPreviewTime] = useState(0);
  
  const progressRef = useRef<HTMLDivElement>(null);
  
  const formatTime = (time: number) => {
    const minutes = Math.floor(time / 60);
    const seconds = Math.floor(time % 60);
    return `${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}`;
  };
  
  const handleMouseMove = useCallback((e: React.MouseEvent<HTMLDivElement>) => {
    if (!progressRef.current) return;
    
    const rect = progressRef.current.getBoundingClientRect();
    const position = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
    const previewTimeValue = position * duration;
    
    setPreviewPosition(position * 100);
    setPreviewTime(previewTimeValue);
    setShowPreview(true);
  }, [duration]);
  
  const handleMouseLeave = () => {
    setShowPreview(false);
  };
  
  const handleClick = (e: React.MouseEvent<HTMLDivElement>) => {
    if (!progressRef.current) return;
    
    const rect = progressRef.current.getBoundingClientRect();
    const position = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
    const seekTime = position * duration;
    
    onSeek(seekTime);
  };

  return (
    <div 
      ref={progressRef}
      className="progress-container relative w-full h-1 bg-secondary bg-opacity-50 rounded cursor-pointer group"
      onMouseMove={handleMouseMove}
      onMouseLeave={handleMouseLeave}
      onClick={handleClick}
    >
      <div 
        className="loaded-bar absolute h-full bg-secondary bg-opacity-40 rounded" 
        style={{ width: `${buffered}%` }}
      ></div>
      <div 
        className="progress-bar absolute h-full bg-accent rounded" 
        style={{ width: `${progress}%` }}
      ></div>
      <div 
        className="scrubber absolute h-3 w-3 bg-accent rounded-full top-1/2 transform -translate-y-1/2" 
        style={{ left: `${progress}%` }}
      ></div>
      
      {showPreview && (
        <div 
          className="preview-thumbnail absolute bottom-8 bg-control-bg p-1 rounded shadow-lg transform -translate-x-1/2" 
          style={{ left: `${previewPosition}%` }}
        >
          <div className="text-xs text-center text-white mt-1">
            {formatTime(previewTime)}
          </div>
        </div>
      )}
    </div>
  );
}
