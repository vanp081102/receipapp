package com.example.recipedrinkapp.ui.register;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.recipedrinkapp.data.repository.AuthRepository;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public class RegisterViewModel extends ViewModel {

    private final AuthRepository authRepository;

    private final MutableLiveData<Boolean> _isLoading = new MutableLiveData<>(false);
    public LiveData<Boolean> isLoading = _isLoading;

    private final MutableLiveData<String> _errorMessage = new MutableLiveData<>();
    public LiveData<String> errorMessage = _errorMessage;

    private final MutableLiveData<Boolean> _registerSuccess = new MutableLiveData<>(false);
    public LiveData<Boolean> registerSuccess = _registerSuccess;

    @Inject
    public RegisterViewModel(AuthRepository authRepository) {
        this.authRepository = authRepository;
    }

    public void register(String name, String email, String password, String confirmPassword) {
        if (name.isEmpty()) {
            _errorMessage.setValue("Please enter your name");
            return;
        }
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _errorMessage.setValue("Invalid email address");
            return;
        }
        if (password.length() < 6) {
            _errorMessage.setValue("Password must be at least 6 characters");
            return;
        }
        if (!password.equals(confirmPassword)) {
            _errorMessage.setValue("Passwords do not match");
            return;
        }

        _isLoading.setValue(true);
        authRepository.register(email, password).addOnCompleteListener(task -> {
            _isLoading.setValue(false);
            if (task.isSuccessful()) {
                _registerSuccess.setValue(true);
            } else {
                _errorMessage.setValue(task.getException() != null ? task.getException().getMessage() : "Registration failed");
            }
        });
    }
}