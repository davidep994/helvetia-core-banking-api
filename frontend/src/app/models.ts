export interface Customer {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  role: 'CUSTOMER' | 'ADMIN';
  status: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  customer: Customer;
}

export interface Account {
  id: number;
  customerId: number;
  iban: string;
  formattedIban: string;
  currency: 'CHF' | 'EUR';
  type: 'CURRENT' | 'SAVINGS';
  status: 'ACTIVE' | 'FROZEN' | 'CLOSED';
  balance: number;
  dailyLimit: number;
  openedAt: string;
}

export interface StatementEntry {
  id: number;
  direction: 'DEBIT' | 'CREDIT';
  amount: number;
  balanceAfter: number;
  transferReference: string;
  transferType: string;
  description: string | null;
  createdAt: string;
}

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface TransferResponse {
  reference: string;
  type: string;
  status: string;
  sourceIban: string | null;
  destinationIban: string | null;
  amount: number;
  currency: string;
  convertedAmount: number | null;
  destinationCurrency: string | null;
  exchangeRate: number | null;
  feeAmount: number | null;
  description: string | null;
  createdAt: string;
}

export interface ExchangeRate {
  baseCurrency: string;
  quoteCurrency: string;
  rate: number;
  updatedAt: string;
}

export interface StandingOrder {
  id: number;
  sourceIban: string;
  destinationIban: string;
  amount: number;
  description: string | null;
  dayOfMonth: number;
  status: 'ACTIVE' | 'CANCELLED';
  nextExecutionDate: string;
  lastExecutedAt: string | null;
  lastFailureReason: string | null;
  createdAt: string;
}

export interface ApiError {
  code: string;
  message: string;
}
