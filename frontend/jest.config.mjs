export default {
  testEnvironment: 'jsdom',
  setupFilesAfterEnv: ['<rootDir>/test/setup.ts'],
  transform: { '\\.[jt]sx?$': '<rootDir>/jest.transform.cjs' },
  moduleNameMapper: { '\\.(css|svg|png|jpg|webp)$': 'identity-obj-proxy' },
  testPathIgnorePatterns: ['/node_modules/', '/dist/'],
};
