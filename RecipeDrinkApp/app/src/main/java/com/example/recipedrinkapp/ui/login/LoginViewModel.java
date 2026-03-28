package com.example.recipedrinkapp.ui.login;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.recipedrinkapp.data.repository.AuthRepository;
import com.google.firebase.auth.AuthResult;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public class LoginViewModel extends ViewModel {

    private final AuthRepository authRepository;

    private final MutableLiveData<Boolean> _isLoading = new MutableLiveData<>(false);
    public LiveData<Boolean> isLoading = _isLoading;

    private final MutableLiveData<String> _errorMessage = new MutableLiveData<>();
    public LiveData<String> errorMessage = _errorMessage;

    private final MutableLiveData<Boolean> _loginSuccess = new MutableLiveData<>(false);
    public LiveData<Boolean> loginSuccess = _loginSuccess;

    @Inject
    public LoginViewModel(AuthRepository authRepository) {
        this.authRepository = authRepository;
    }

    public void login(String email, String password) {
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _errorMessage.setValue("Invalid email address");
            return;
        }
        if (password.length() < 6) {
            _errorMessage.setValue("Password must be at least 6 characters");
            return;
        }

        _isLoading.setValue(true);
        authRepository.login(email, password).addOnCompleteListener(task -> {
            _isLoading.setValue(false);
            if (task.isSuccessful()) {
                _loginSuccess.setValue(true);
            } else {
                _errorMessage.setValue(task.getException() != null ? task.getException().getMessage() : "Login failed");
            }
        });
    }

    public void resetPassword(String email) {
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _errorMessage.setValue("Enter a valid email to reset password");
            return;
        }
        _isLoading.setValue(true);
        authRepository.sendPasswordResetEmail(email).addOnCompleteListener(task -> {
            _isLoading.setValue(false);
            if (task.isSuccessful()) {
                _errorMessage.setValue("Reset link sent to your email");
            } else {
                _errorMessage.setValue(task.getException() != null ? task.getException().getMessage() : "Failed to send reset email");
            }
        });
    }
}