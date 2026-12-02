import { useState, useRef, useEffect, useCallback } from 'react';

export function useVideoPlayer(containerRef: React.RefObject<HTMLDivElement>) {
  const videoRef = useRef<HTMLVideoElement>(null);
  const [isPlaying, setIsPlaying] = useState(false);
  const [progress, setProgress] = useState(0);
  const [buffered, setBuffered] = useState(0);
  const [volume, setVolume] = useState(0.8);
  const [previousVolume, setPreviousVolume] = useState(0.8);
  const [isMuted, setIsMuted] = useState(false);
  const [duration, setDuration] = useState(0);
  const [currentTime, setCurrentTime] = useState(0);
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [isBuffering, setIsBuffering] = useState(false);
  const [showControls, setShowControls] = useState(true);
  const [playbackRate, setPlaybackRate] = useState(1.0);
  
  const controlsTimeoutRef = useRef<NodeJS.Timeout | null>(null);
  
  // Simulate buffering for demonstration purposes
  useEffect(() => {
    const simulateBuffering = () => {
      if (Math.random() > 0.7 && isPlaying) {
        setIsBuffering(true);
        setTimeout(() => setIsBuffering(false), 2000);
      }
    };
    
    // Only use for testing - comment out for production
    // const interval = setInterval(simulateBuffering, 30000);
    // return () => clearInterval(interval);
  }, [isPlaying]);
  
  // Update video element when properties change
  useEffect(() => {
    const video = videoRef.current;
    if (!video) return;
    
    // Update playback rate
    video.playbackRate = playbackRate;
    
    // Update volume
    video.volume = isMuted ? 0 : volume;
    
    // Handle metadata loaded - get duration
    const handleLoadedMetadata = () => {
      setDuration(video.duration);
    };
    
    // Handle waiting/buffering
    const handleWaiting = () => {
      setIsBuffering(true);
    };
    
    // Handle playing after buffering
    const handlePlaying = () => {
      setIsBuffering(false);
    };
    
    video.addEventListener('loadedmetadata', handleLoadedMetadata);
    video.addEventListener('waiting', handleWaiting);
    video.addEventListener('playing', handlePlaying);
    
    return () => {
      video.removeEventListener('loadedmetadata', handleLoadedMetadata);
      video.removeEventListener('waiting', handleWaiting);
      video.removeEventListener('playing', handlePlaying);
    };
  }, [volume, isMuted, playbackRate]);
  
  // Handle fullscreen changes
  useEffect(() => {
    const handleFullscreenChange = () => {
      setIsFullscreen(!!document.fullscreenElement);
    };
    
    document.addEventListener('fullscreenchange', handleFullscreenChange);
    
    return () => {
      document.removeEventListener('fullscreenchange', handleFullscreenChange);
    };
  }, []);
  
  // Reset controls timeout when showControls changes
  useEffect(() => {
    if (!showControls || !isPlaying) return;
    
    if (controlsTimeoutRef.current) {
      clearTimeout(controlsTimeoutRef.current);
    }
    
    controlsTimeoutRef.current = setTimeout(() => {
      setShowControls(false);
    }, 3000);
    
    return () => {
      if (controlsTimeoutRef.current) {
        clearTimeout(controlsTimeoutRef.current);
      }
    };
  }, [showControls, isPlaying]);
  
  const togglePlay = useCallback(() => {
    const video = videoRef.current;
    if (!video) return;
    
    if (video.paused) {
      video.play().then(() => {
        setIsPlaying(true);
      }).catch(error => {
        console.error("Error playing video:", error);
      });
    } else {
      video.pause();
      setIsPlaying(false);
    }
    
    // Show controls when play state changes
    setShowControls(true);
  }, []);
  
  const handleTimeUpdate = useCallback(() => {
    const video = videoRef.current;
    if (!video) return;
    
    // Update current time
    setCurrentTime(video.currentTime);
    
    // Update progress percentage
    const progressPercent = (video.currentTime / video.duration) * 100;
    setProgress(progressPercent);
    
    // Update buffered amount
    if (video.buffered.length > 0) {
      const bufferedEnd = video.buffered.end(video.buffered.length - 1);
      const bufferedPercent = (bufferedEnd / video.duration) * 100;
      setBuffered(bufferedPercent);
    }
  }, []);
  
  const handleSeek = useCallback((seekTime: number) => {
    const video = videoRef.current;
    if (!video) return;
    
    video.currentTime = seekTime;
    setCurrentTime(seekTime);
    
    const progressPercent = (seekTime / video.duration) * 100;
    setProgress(progressPercent);
  }, []);
  
  const handleVolumeChange = useCallback((value: number) => {
    const video = videoRef.current;
    if (!video) return;
    
    setVolume(value);
    setPreviousVolume(value);
    video.volume = value;
    
    if (value === 0) {
      setIsMuted(true);
    } else {
      setIsMuted(false);
    }
  }, []);
  
  const toggleMute = useCallback(() => {
    const video = videoRef.current;
    if (!video) return;
    
    if (isMuted) {
      setIsMuted(false);
      setVolume(previousVolume);
      video.volume = previousVolume;
    } else {
      setIsMuted(true);
      video.volume = 0;
    }
  }, [isMuted, previousVolume]);
  
  const toggleFullscreen = useCallback(() => {
    if (!containerRef.current) return;
    
    if (!document.fullscreenElement) {
      containerRef.current.requestFullscreen().catch(err => {
        console.error(`Error attempting to enable fullscreen: ${err.message}`);
      });
    } else {
      document.exitFullscreen();
    }
  }, [containerRef]);
  
  const skip = useCallback((seconds: number) => {
    const video = videoRef.current;
    if (!video) return;
    
    const newTime = Math.max(0, Math.min(video.duration, video.currentTime + seconds));
    video.currentTime = newTime;
    setCurrentTime(newTime);
    
    const progressPercent = (newTime / video.duration) * 100;
    setProgress(progressPercent);
  }, []);
  
  const handleKeyboardShortcuts = useCallback((e: KeyboardEvent) => {
    const key = e.key.toLowerCase();
    
    if (key === ' ' || key === 'k') {
      // Space or K for play/pause
      togglePlay();
      e.preventDefault();
    } else if (key === 'arrowright') {
      // Right arrow to skip forward
      skip(10);
      e.preventDefault();
    } else if (key === 'arrowleft') {
      // Left arrow to skip backward
      skip(-10);
      e.preventDefault();
    } else if (key === 'arrowup') {
      // Up arrow to increase volume
      handleVolumeChange(Math.min(1, volume + 0.1));
      e.preventDefault();
    } else if (key === 'arrowdown') {
      // Down arrow to decrease volume
      handleVolumeChange(Math.max(0, volume - 0.1));
      e.preventDefault();
    } else if (key === 'm') {
      // M to mute/unmute
      toggleMute();
      e.preventDefault();
    } else if (key === 'f') {
      // F for fullscreen
      toggleFullscreen();
      e.preventDefault();
    }
  }, [togglePlay, skip, volume, handleVolumeChange, toggleMute, toggleFullscreen]);
  
  return {
    videoRef,
    isPlaying,
    progress,
    buffered,
    volume,
    isMuted,
    duration,
    currentTime,
    isFullscreen,
    isBuffering,
    showControls,
    togglePlay,
    handleTimeUpdate,
    handleSeek,
    handleVolumeChange,
    toggleMute,
    toggleFullscreen,
    handleKeyboardShortcuts,
    skip,
    setShowControls,
    playbackRate,
    setPlaybackRate,
  };
}
