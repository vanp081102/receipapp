using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Runtime.CompilerServices;
using System.Windows.Input;
using System.Timers;

namespace TheMaster.ViewModels
{
    public class FocusViewModel : INotifyPropertyChanged
    {
        private Timer _timer;
        private int _remainingSeconds;
        private string _timerDisplay = "25:00";
        private bool _isRunning;
        private string _monsterStatus = "Đang chờ mày bắt đầu đấy, đồ lười!";
        private string _monsterImage = "monster_idle.png";

        public event PropertyChangedEventHandler PropertyChanged;

        public string TimerDisplay
        {
            get => _timerDisplay;
            set { _timerDisplay = value; OnPropertyChanged(); }
        }

        public string MonsterStatus
        {
            get => _monsterStatus;
            set { _monsterStatus = value; OnPropertyChanged(); }
        }

        public bool IsRunning
        {
            get => _isRunning;
            set { _isRunning = value; OnPropertyChanged(); }
        }

        public ICommand StartCommand { get; }
        public ICommand StopCommand { get; }

        public FocusViewModel()
        {
            StartCommand = new RelayCommand(StartTimer);
            StopCommand = new RelayCommand(StopTimer);

            _timer = new Timer(1000);
            _timer.Elapsed += OnTimerElapsed;
        }

        private void StartTimer()
        {
            if (IsRunning) return;

            _remainingSeconds = 25 * 60; // Default 25 mins
            IsRunning = true;
            MonsterStatus = "Tập trung vào! Tao đang theo dõi đấy...";
            _timer.Start();
        }

        private void StopTimer()
        {
            if (!IsRunning) return;

            _timer.Stop();
            IsRunning = false;
            TriggerPunishment("Mày vừa bỏ cuộc à? Thật thảm hại!");
        }

        private void OnTimerElapsed(object sender, ElapsedEventArgs e)
        {
            if (_remainingSeconds > 0)
            {
                _remainingSeconds--;
                UpdateDisplay();
            }
            else
            {
                _timer.Stop();
                IsRunning = false;
                MonsterStatus = "Cũng tạm đấy, nhưng đừng có mà tự mãn.";
                // Save progress to SQLite/Preferences here
            }
        }

        private void UpdateDisplay()
        {
            int minutes = _remainingSeconds / 60;
            int seconds = _remainingSeconds % 60;
            TimerDisplay = $"{minutes:D2}:{seconds:D2}";
        }

        public void TriggerPunishment(string message)
        {
            MonsterStatus = message;
            // Logic to decrease monster level/points
        }

        protected void OnPropertyChanged([CallerMemberName] string propertyName = null)
        {
            PropertyChanged?.Invoke(this, new PropertyChangedEventArgs(propertyName));
        }
    }

    public class RelayCommand : ICommand
    {
        private readonly Action _execute;
        public RelayCommand(Action execute) => _execute = execute;
        public bool CanExecute(object parameter) => true;
        public void Execute(object parameter) => _execute();
        public event EventHandler CanExecuteChanged;
    }
}
