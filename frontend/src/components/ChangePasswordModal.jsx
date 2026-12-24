import { useState } from 'react';
import { api, tokenStore } from '../api';
import Modal from './Modal';
import { Field, useForm } from './Form';
import { useToast } from './Toast';

export default function ChangePasswordModal({ onClose }) {
  const toast = useToast();
  const { values, errors, submitting, set, submit } = useForm({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  });
  const [formError, setFormError] = useState('');

  function handleSubmit(e) {
    e.preventDefault();
    setFormError('');

    if (values.newPassword !== values.confirmPassword) {
      setFormError('New password and confirmation do not match');
      return;
    }
    if (values.currentPassword === values.newPassword) {
      setFormError('New password must be different from the current password');
      return;
    }

    submit(
      (v) =>
        api.post('/api/auth/change-password', {
          currentPassword: v.currentPassword,
          newPassword: v.newPassword,
        }),
      {
        onSuccess: (res) => {
          if (res?.token) tokenStore.set(res.token);
          toast('Password updated successfully');
          onClose();
        },
        onError: (err) => setFormError(err.message),
      },
    );
  }

  return (
    <Modal title="Change password" subtitle="Update the password for your account." onClose={onClose}>
      <form className="form-grid" onSubmit={handleSubmit}>
        <Field label="Current password" error={errors.currentPassword} wide>
          <input
            type="password"
            value={values.currentPassword}
            onChange={set('currentPassword')}
            required
            autoComplete="current-password"
            autoFocus
          />
        </Field>
        <Field label="New password" error={errors.newPassword} hint="At least 8 characters">
          <input
            type="password"
            value={values.newPassword}
            onChange={set('newPassword')}
            required
            minLength={8}
            maxLength={100}
            autoComplete="new-password"
          />
        </Field>
        <Field label="Confirm new password">
          <input
            type="password"
            value={values.confirmPassword}
            onChange={set('confirmPassword')}
            required
            minLength={8}
            maxLength={100}
            autoComplete="new-password"
          />
        </Field>
        {formError && <div className="alert alert-error field-wide">{formError}</div>}
        <div className="form-actions field-wide">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={submitting}>
            {submitting ? <span className="spinner sm" /> : 'Update password'}
          </button>
        </div>
      </form>
    </Modal>
  );
}
